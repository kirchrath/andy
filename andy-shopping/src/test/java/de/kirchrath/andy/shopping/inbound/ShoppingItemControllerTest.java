package de.kirchrath.andy.shopping.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.shopping.config.TestcontainersConfig;
import de.kirchrath.andy.shopping.data.entity.LifeArea;
import de.kirchrath.andy.shopping.data.entity.ProjectProjection;
import de.kirchrath.andy.shopping.data.entity.ProjectStatus;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemSource;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;
import de.kirchrath.andy.shopping.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ShoppingItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ShoppingItemRepository shoppingItemRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        shoppingItemRepository.deleteAll();
    }

    @Test
    void thatListingShouldResultIntoTheItemsByCategoryAndNameWithoutCategoryLast() throws Exception {
        // given
        var withoutCategory = save("Batteries", null, ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        var fruit = save("Pear", "Fruit", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        var dairy = save("Milk", "dairy", ShoppingItemStatus.BOUGHT, LifeArea.PERSONAL);
        var apple = save("apple", "Fruit", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        save("Removed", "Fruit", ShoppingItemStatus.REMOVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/shopping-items").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(dairy.id().toString(), apple.id().toString(),
                        fruit.id().toString(), withoutCategory.id().toString())))
                .andExpect(jsonPath("$.items[0].name").value("Milk"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unit").value("l"))
                .andExpect(jsonPath("$.items[0].status").value("BOUGHT"))
                .andExpect(jsonPath("$.items[3].category").doesNotExist())
                .andExpect(jsonPath("$.totalCount").value(4));
    }

    @Test
    void thatListingByStatusAreaAndProjectShouldResultIntoTheMatchingItemsOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        save("Open", "A", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        var bought = save("Bought", "A", ShoppingItemStatus.BOUGHT, LifeArea.PERSONAL);
        var work = save("Work", "A", ShoppingItemStatus.OPEN, LifeArea.WORK);
        var inProject = shoppingItemRepository.save(save("In project", "A", ShoppingItemStatus.OPEN, LifeArea.PERSONAL)
                .toBuilder().projectId(projectId).build());
        var removed = save("Removed", "A", ShoppingItemStatus.REMOVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/shopping-items").param("status", "BOUGHT").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(bought.id().toString())));
        mockMvc.perform(get("/shopping-items").param("status", "REMOVED").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(removed.id().toString())));
        mockMvc.perform(get("/shopping-items").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())));
        mockMvc.perform(get("/shopping-items").param("project", projectId.toString()).with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(inProject.id().toString())));
    }

    @Test
    void thatListingTheCategoriesShouldResultIntoTheSortedCategoriesOfTheAreasWithoutDuplicates() throws Exception {
        // given
        save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        save("Cheese", "Dairy", ShoppingItemStatus.BOUGHT, LifeArea.PERSONAL);
        save("Apple", "fruit", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        save("Batteries", null, ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        save("Paper", "Office", ShoppingItemStatus.OPEN, LifeArea.WORK);
        save("Gone", "Removed", ShoppingItemStatus.REMOVED, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/shopping-items/categories").param("area", "PERSONAL").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"Dairy\",\"fruit\"]"));
        mockMvc.perform(get("/shopping-items/categories").with(jwt()))
                .andExpect(content().json("[\"Dairy\",\"fruit\",\"Office\"]"));
    }

    @Test
    void thatGettingAnItemShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var item = save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/shopping-items/{id}", item.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Milk"))
                .andExpect(jsonPath("$.data.note").value("organic"))
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.data.origin").doesNotExist())
                .andExpect(jsonPath("$.audit.version").value(0));
        mockMvc.perform(get("/shopping-items/{id}", UUID.randomUUID()).with(jwt()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/shopping-items")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatCreatingAnItemShouldResultIntoAnOpenManualItem() throws Exception {
        // when / then
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"area": "PERSONAL", "name": "  Tea ", "quantity": 1.5, "unit": " kg ",
                                 "category": " ", "note": "green"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Tea"))
                .andExpect(jsonPath("$.data.quantity").value(1.5))
                .andExpect(jsonPath("$.data.unit").value("kg"))
                .andExpect(jsonPath("$.data.category").doesNotExist())
                .andExpect(jsonPath("$.data.note").value("green"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.source").value("MANUAL"))
                .andExpect(jsonPath("$.data.sourceId").doesNotExist())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(shoppingItemRepository.findAll()).singleElement()
                .satisfies(item -> assertThat(item.source()).isEqualTo(ShoppingItemSource.MANUAL));
    }

    @Test
    void thatCreatingAnInvalidItemShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"area\": \"PERSONAL\", \"name\": \" \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Tea\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"area\": \"PERSONAL\", \"name\": \"Tea\", \"quantity\": -1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatCreatingAnItemWithAnActiveProjectOfItsAreaShouldResultIntoThatProject() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);
        var archived = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var foreign = project(LifeArea.WORK, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(projectId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(archived)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(foreign)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/shopping-items").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatUpdatingAnItemShouldResultIntoTheNewDataAnEditedItemAndANewVersion() throws Exception {
        // given
        var item = save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(update(item, "{\"name\": \" Oat drink \", \"quantity\": 3, \"unit\": \"\", \"version\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Oat drink"))
                .andExpect(jsonPath("$.data.quantity").value(3))
                .andExpect(jsonPath("$.data.unit").doesNotExist())
                .andExpect(jsonPath("$.data.category").doesNotExist())
                .andExpect(jsonPath("$.data.note").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
    }

    @Test
    void thatUpdatingWithAnOldVersionShouldResultIntoAConflict() throws Exception {
        // given
        var item = save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(update(item, "{\"name\": \"Oat drink\", \"version\": 7}"))
                .andExpect(status().isConflict());
        mockMvc.perform(update(item, "{\"name\": \" \", \"version\": 0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/shopping-items/{id}", UUID.randomUUID()).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"X\", \"version\": 0}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingTheProjectShouldResultIntoAnActiveProjectOfTheAreaOrTheKeptOneOrNone() throws Exception {
        // given
        var active = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);
        var archived = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var foreign = project(LifeArea.WORK, ProjectStatus.ACTIVE);
        var item = save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(update(item, "{\"name\": \"Milk\", \"projectId\": \"" + foreign + "\", \"version\": 0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(update(item, "{\"name\": \"Milk\", \"projectId\": \"" + archived + "\", \"version\": 0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(update(item, "{\"name\": \"Milk\", \"projectId\": \"" + active + "\", \"version\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(active.toString()));
        mockMvc.perform(put("/shopping-items/{id}", item.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Milk\", \"projectId\": \"" + active + "\", \"version\": 1}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/shopping-items/{id}", item.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Milk\", \"version\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    @Test
    void thatBuyingReopeningAndRemovingAnItemShouldResultIntoTheMatchingStatus() throws Exception {
        // given
        var item = save("Milk", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(post("/shopping-items/{id}/buy", item.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("BOUGHT"))
                .andExpect(jsonPath("$.data.boughtDate").exists())
                .andExpect(jsonPath("$.data.edited").value(false));
        mockMvc.perform(post("/shopping-items/{id}/buy", item.id()).with(jwt()))
                .andExpect(jsonPath("$.audit.version").value(1));
        mockMvc.perform(post("/shopping-items/{id}/reopen", item.id()).with(jwt()))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.boughtDate").doesNotExist());
        mockMvc.perform(post("/shopping-items/{id}/reopen", item.id()).with(jwt()))
                .andExpect(jsonPath("$.audit.version").value(2));
        mockMvc.perform(post("/shopping-items/{id}/remove", item.id()).with(jwt()))
                .andExpect(jsonPath("$.data.status").value("REMOVED"));
        mockMvc.perform(post("/shopping-items/{id}/remove", item.id()).with(jwt()))
                .andExpect(jsonPath("$.audit.version").value(3));
        mockMvc.perform(post("/shopping-items/{id}/reopen", item.id()).with(jwt()))
                .andExpect(jsonPath("$.data.status").value("OPEN"));
        mockMvc.perform(post("/shopping-items/{id}/buy", UUID.randomUUID()).with(jwt()))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatRemovingTheBoughtItemsShouldResultIntoRemovedItemsOfTheAreasAndTheirNumber() throws Exception {
        // given
        var bought = save("Milk", "Dairy", ShoppingItemStatus.BOUGHT, LifeArea.PERSONAL);
        var open = save("Cheese", "Dairy", ShoppingItemStatus.OPEN, LifeArea.PERSONAL);
        var work = save("Paper", "Office", ShoppingItemStatus.BOUGHT, LifeArea.WORK);

        // when / then
        mockMvc.perform(post("/shopping-items/remove-bought").param("area", "PERSONAL").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.removed").value(1));
        assertThat(shoppingItemRepository.findById(bought.id())).get().extracting(ShoppingItem::status)
                .isEqualTo(ShoppingItemStatus.REMOVED);
        assertThat(shoppingItemRepository.findById(open.id())).get().extracting(ShoppingItem::status)
                .isEqualTo(ShoppingItemStatus.OPEN);
        mockMvc.perform(post("/shopping-items/remove-bought").with(jwt()))
                .andExpect(jsonPath("$.removed").value(1));
        assertThat(shoppingItemRepository.findById(work.id())).get().extracting(ShoppingItem::status)
                .isEqualTo(ShoppingItemStatus.REMOVED);
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/shopping-items/{id}/buy", UUID.randomUUID())
                .with(jwt())
                .header(HttpHeaders.ORIGIN, "https://andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }

    private MockHttpServletRequestBuilder update(ShoppingItem item, String body) {
        return put("/shopping-items/{id}", item.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String createJson(UUID projectId) {
        return "{\"area\": \"PERSONAL\", \"name\": \"Tea\", \"projectId\": \"" + projectId + "\"}";
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, area, status));
        return projectId;
    }

    private ShoppingItem save(String name, String category, ShoppingItemStatus status, LifeArea area) {
        return shoppingItemRepository.save(ShoppingItem.builder()
                .source(ShoppingItemSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .name(name)
                .quantity(new BigDecimal("2"))
                .unit("l")
                .category(category)
                .note("organic")
                .status(status)
                .edited(false)
                .build());
    }
}
