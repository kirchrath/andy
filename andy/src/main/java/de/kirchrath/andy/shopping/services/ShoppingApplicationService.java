package de.kirchrath.andy.shopping.services;

import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisShoppingEventDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;

@Service
public class ShoppingApplicationService {

    private final ShoppingDomainService domainService;

    public ShoppingApplicationService(ShoppingDomainService domainService) {
        this.domainService = domainService;
    }

    public ShoppingItemListDto listItems() {
        return domainService.listItems();
    }

    public ShoppingItemDto addItem(String text, Integer quantity) {
        return domainService.addItem(text, quantity);
    }

    public ShoppingItemDto updateItem(UUID id, ShoppingItemUpdateDto update) {
        return domainService.updateItem(id, update);
    }

    public ShoppingItemDto checkItem(UUID id) {
        return domainService.checkItem(id);
    }

    public ShoppingItemDto uncheckItem(UUID id) {
        return domainService.uncheckItem(id);
    }

    public void deleteItem(UUID id) {
        domainService.deleteItem(id);
    }

    public void applyFromAnalysis(AnalysisShoppingEventDto event) {
        domainService.applyFromAnalysis(event);
    }

    public void removeChecked() {
        domainService.removeChecked();
    }
}
