package de.kirchrath.andy.shopping.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import de.kirchrath.andy.shopping.config.TestcontainersConfig;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.LifeArea;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemSource;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.data.entity.ProjectProjection;
import de.kirchrath.andy.shopping.data.entity.ProjectStatus;
import de.kirchrath.andy.shopping.data.repository.CoreShoppingItemProjectionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreShoppingItemEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_ITEM_TOPIC = "andy_core_shopping_item";
    private static final String ITEM_TOPIC = "andy_shopping_item";
    private static final String DLT = "andy_shopping_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private ShoppingItemRepository shoppingItemRepository;

    @Autowired
    private CoreShoppingItemProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        shoppingItemRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(ITEM_TOPIC, DLT));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
        coreProducer.destroy();
    }

    @Test
    void thatANewCoreItemShouldResultIntoAnOpenItemAndAPublishedItemEvent() {
        // given
        var coreId = UUID.randomUUID();

        // when
        sendCoreItem(coreId, 0, "Milk", "2", "l", null);

        // then
        var event = awaitRecord(ITEM_TOPIC);
        var item = shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, coreId).orElseThrow();
        assertThat(item.name()).isEqualTo("Milk");
        assertThat(item.quantity()).isEqualByComparingTo("2");
        assertThat(item.unit()).isEqualTo("l");
        assertThat(item.category()).isEqualTo("Dairy");
        assertThat(item.note()).isEqualTo("organic");
        assertThat(item.status()).isEqualTo(ShoppingItemStatus.OPEN);
        assertThat(item.edited()).isFalse();
        assertThat(item.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreShoppingItemId(coreId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(item.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("name").asString()).isEqualTo("Milk");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreId.toString());
        assertThat(event.get("data").get("status").asString()).isEqualTo("OPEN");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreItemShouldResultIntoAnUpdatedItem() {
        // given
        var coreId = UUID.randomUUID();
        sendCoreItem(coreId, 0, "Milk", "2", "l", null);
        awaitRecord(ITEM_TOPIC);

        // when
        sendCoreItem(coreId, 1, "Oat drink", "1", "l", null);

        // then
        var event = awaitRecord(ITEM_TOPIC);
        var item = shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, coreId).orElseThrow();
        assertThat(item.name()).isEqualTo("Oat drink");
        assertThat(item.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreShoppingItemId(coreId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreItemShouldResultIntoAnUnchangedItem() {
        // given
        var coreId = UUID.randomUUID();
        sendCoreItem(coreId, 2, "Milk", "2", "l", null);
        awaitRecord(ITEM_TOPIC);

        // when
        sendCoreItem(coreId, 2, "Same version", "2", "l", null);
        sendCoreItem(coreId, 1, "Older version", "2", "l", null);
        sendCoreItem(coreId, 3, "Newer version", "2", "l", null);

        // then
        var event = awaitRecord(ITEM_TOPIC);
        assertThat(event.get("data").get("name").asString()).isEqualTo("Newer version");
        assertThat(projectionRepository.findByCoreShoppingItemId(coreId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatANewerVersionOfAnEditedCoreItemShouldResultIntoTheKeptUserChanges() {
        // given
        var coreId = UUID.randomUUID();
        sendCoreItem(coreId, 0, "Milk", "2", "l", null);
        awaitRecord(ITEM_TOPIC);
        var item = shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, coreId).orElseThrow();
        shoppingItemRepository.save(item.toBuilder().name("Edited by the user").edited(true).build());

        // when
        sendCoreItem(coreId, 1, "Oat drink", "2", "l", null);

        // then
        await().atMost(TIMEOUT).until(() -> projectionRepository.findByCoreShoppingItemId(coreId).orElseThrow().version() == 1L);
        assertThat(shoppingItemRepository.findById(item.id())).get().extracting(ShoppingItem::name).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreItemThatIsOnTheListAlreadyShouldResultIntoTheSumOfTheQuantities() {
        // given
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        sendCoreItem(first, 0, "Milk", "2", "l", null);
        awaitRecord(ITEM_TOPIC);

        // when
        sendCoreItem(second, 0, " milk ", "1.5", "L", null);

        // then
        var event = awaitRecord(ITEM_TOPIC);
        var items = shoppingItemRepository.findByAreaAndStatus(LifeArea.WORK, ShoppingItemStatus.OPEN);
        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item.name()).isEqualTo("Milk");
            assertThat(item.quantity()).isEqualByComparingTo(new BigDecimal("3.5"));
        });
        assertThat(event.get("id").asString()).isEqualTo(items.getFirst().id().toString());
        assertThat(shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, second)).isEmpty();
        assertThat(projectionRepository.findByCoreShoppingItemId(second).orElseThrow().version()).isZero();
    }

    @Test
    void thatAMergedCoreItemShouldResultIntoNothingForNewerVersions() {
        // given
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        sendCoreItem(first, 0, "Milk", "2", "l", null);
        sendCoreItem(second, 0, "Milk", "1", "l", null);
        awaitRecords(ITEM_TOPIC, 2);

        // when
        sendCoreItem(second, 1, "Milk", "9", "l", null);

        // then
        await().atMost(TIMEOUT).until(() -> projectionRepository.findByCoreShoppingItemId(second).orElseThrow().version() == 1L);
        assertThat(shoppingItemRepository.findByAreaAndStatus(LifeArea.WORK, ShoppingItemStatus.OPEN)).singleElement()
                .satisfies(item -> assertThat(item.quantity()).isEqualByComparingTo("3"));
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatMergingWithoutQuantitiesShouldResultIntoTheQuantityThereIs() {
        // given
        var withoutQuantity = UUID.randomUUID();
        sendCoreItem(withoutQuantity, 0, "Bread", null, null, null);
        awaitRecord(ITEM_TOPIC);

        // when
        sendCoreItem(UUID.randomUUID(), 0, "Bread", "2", null, null);
        awaitRecord(ITEM_TOPIC);
        sendCoreItem(UUID.randomUUID(), 0, "Bread", null, null, null);
        awaitRecord(ITEM_TOPIC);

        // then
        assertThat(shoppingItemRepository.findByAreaAndStatus(LifeArea.WORK, ShoppingItemStatus.OPEN)).singleElement()
                .satisfies(item -> assertThat(item.quantity()).isEqualByComparingTo("2"));
    }

    @Test
    void thatACoreItemWithAnotherUnitOrOfABoughtOneShouldResultIntoAnotherItem() {
        // given
        var milk = UUID.randomUUID();
        sendCoreItem(milk, 0, "Milk", "2", "l", null);
        awaitRecord(ITEM_TOPIC);
        var bought = shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, milk).orElseThrow();

        // when
        sendCoreItem(UUID.randomUUID(), 0, "Milk", "1", "pack", null);
        awaitRecord(ITEM_TOPIC);
        shoppingItemRepository.save(bought.toBuilder().status(ShoppingItemStatus.BOUGHT).build());
        sendCoreItem(UUID.randomUUID(), 0, "Milk", "1", "l", null);
        awaitRecord(ITEM_TOPIC);

        // then
        assertThat(shoppingItemRepository.findByAreaAndStatus(LifeArea.WORK, ShoppingItemStatus.OPEN)).hasSize(2);
    }

    @Test
    void thatACoreItemWithAProjectShouldResultIntoAnItemWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreItem(withProject, 0, "Milk", "2", "l", projectId);
        sendCoreItem(withRejected, 0, "Bread", "1", null, rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, withRejected).isPresent());
        assertThat(shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatAnUnreadableCoreItemShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_ITEM_TOPIC, coreId, "no json")).join();

        // then
        assertThat(awaitRecords(DLT).getFirst()).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreShoppingItemId(coreId)).isEmpty();
    }

    @Test
    void thatAFailingCoreItemShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreId = UUID.randomUUID();

        // when
        sendCoreItem(coreId, 0, null, "2", "l", null);

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreId.toString());
        assertThat(shoppingItemRepository.findBySourceAndSourceId(ShoppingItemSource.CORE, coreId)).isEmpty();
        assertThat(projectionRepository.findByCoreShoppingItemId(coreId)).isEmpty();
    }

    private void sendCoreItem(UUID coreId, long version, String name, String quantity, String unit, UUID projectId) {
        var data = new java.util.LinkedHashMap<String, Object>();
        data.put("name", name);
        data.put("quantity", quantity == null ? null : new BigDecimal(quantity));
        data.put("unit", unit);
        data.put("category", "Dairy");
        data.put("note", "organic");
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "SHOPPING_ITEM",
                "id", coreId,
                "area", "WORK",
                "audit", Map.of(
                        "createdDate", "2026-11-26T10:00:00+01:00",
                        "lastModifiedDate", "2026-11-26T10:00:00+01:00",
                        "version", version),
                "data", data));
        if (projectId != null) {
            event.put("projectId", projectId);
        }
        coreProducer.send(CORE_ITEM_TOPIC, coreId, jsonMapper.writeValueAsString(event)).join();
    }

    private JsonNode awaitRecord(String topic) {
        return jsonMapper.readTree(awaitRecords(topic).getFirst());
    }

    private List<String> awaitRecords(String topic) {
        return awaitRecords(topic, 1);
    }

    private List<String> awaitRecords(String topic, int count) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(topic)
                    .forEach(record -> values.add(record.value()));
            return values.size() >= count;
        });
        return values;
    }
}
