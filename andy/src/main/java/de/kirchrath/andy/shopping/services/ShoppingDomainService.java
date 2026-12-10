package de.kirchrath.andy.shopping.services;

import java.util.Comparator;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.analysis.api.AnalysisShoppingActionDto;
import de.kirchrath.andy.analysis.api.AnalysisShoppingEventDto;
import de.kirchrath.andy.shopping.converter.ShoppingItemConverter;
import de.kirchrath.andy.shopping.data.entity.ShoppingInstruction;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.repository.ShoppingInstructionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;
import de.kirchrath.andy.shopping.exception.ShoppingItemNotFoundException;
import de.kirchrath.andy.shopping.exception.ShoppingItemVersionConflictException;

/** The shopping list of the tenant of the context: one list for all members. */
@Service
@Transactional
public class ShoppingDomainService {

    private static final Comparator<ShoppingItem> OPEN_OLDEST_FIRST = Comparator.comparing(ShoppingItem::createdDate)
            .thenComparing(ShoppingItem::id);
    private static final Comparator<ShoppingItem> CHECKED_LAST_FIRST = Comparator.comparing(ShoppingItem::checkedDate).reversed()
            .thenComparing(ShoppingItem::id);

    private final ShoppingItemRepository repository;
    private final ShoppingInstructionRepository instructionRepository;
    private final ShoppingItemConverter converter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public ShoppingDomainService(ShoppingItemRepository repository, ShoppingInstructionRepository instructionRepository,
            ShoppingItemConverter converter, TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.instructionRepository = instructionRepository;
        this.converter = converter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ShoppingItemListDto listItems() {
        var all = repository.findAll();
        var open = all.stream().filter(item -> !item.checked()).sorted(OPEN_OLDEST_FIRST);
        var checked = all.stream().filter(ShoppingItem::checked).sorted(CHECKED_LAST_FIRST);
        return new ShoppingItemListDto(java.util.stream.Stream.concat(open, checked).map(converter::toDto).toList());
    }

    /** Adds the item; an open item of the same text gets the quantity added instead of a second one. */
    public ShoppingItemDto addItem(String text, Integer quantity) {
        var amount = quantity == null ? 1 : quantity;
        var existing = repository.findFirstByCheckedFalseAndTextKeyOrderByCreatedDate(ShoppingItemConverter.keyOf(text));
        return save(existing.map(item -> item.toBuilder().quantity(item.quantity() + amount).build())
                .orElseGet(() -> converter.toNewItem(text, amount)));
    }

    /**
     * Applies an instruction of the analysis: {@code ADD} adds the item, {@code CHECK} checks the oldest open item of the text (none:
     * nothing). An event delivered again (same id) changes nothing.
     */
    public void applyFromAnalysis(AnalysisShoppingEventDto event) {
        if (instructionRepository.existsById(event.id())) {
            return;
        }
        instructionRepository.save(new ShoppingInstruction(event.id(), null));
        if (event.action() == AnalysisShoppingActionDto.ADD) {
            addItem(event.text(), event.quantity());
        } else {
            repository.findFirstByCheckedFalseAndTextKeyOrderByCreatedDate(ShoppingItemConverter.keyOf(event.text()))
                    .ifPresent(item -> checkItem(item.id()));
        }
    }

    public ShoppingItemDto updateItem(UUID id, ShoppingItemUpdateDto update) {
        var item = find(id);
        if (!item.version().equals(update.version())) {
            throw new ShoppingItemVersionConflictException(id, update.version(), item.version());
        }
        return save(item.toBuilder().text(update.text().strip()).textKey(ShoppingItemConverter.keyOf(update.text()))
                .quantity(update.quantity()).build());
    }

    public ShoppingItemDto checkItem(UUID id) {
        var item = find(id);
        return item.checked() ? converter.toDto(item) : save(item.toBuilder().checked(true).checkedDate(timeProvider.now()).build());
    }

    public ShoppingItemDto uncheckItem(UUID id) {
        var item = find(id);
        return item.checked() ? save(item.toBuilder().checked(false).checkedDate(null).build()) : converter.toDto(item);
    }

    public void deleteItem(UUID id) {
        remove(find(id));
    }

    /** Removes all checked items. */
    public void removeChecked() {
        repository.findByCheckedTrue().forEach(this::remove);
    }

    private void remove(ShoppingItem item) {
        repository.delete(item);
        eventPublisher.publishEvent(new ShoppingItemChangedEvent(converter.toDeletedEventDto(item)));
    }

    private ShoppingItem find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ShoppingItemNotFoundException(id));
    }

    private ShoppingItemDto save(ShoppingItem item) {
        var saved = repository.save(item);
        eventPublisher.publishEvent(new ShoppingItemChangedEvent(converter.toEventDto(saved)));
        return converter.toDto(saved);
    }
}
