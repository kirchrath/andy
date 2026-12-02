package de.kirchrath.andy.shopping.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.shopping.dto.LifeAreaDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemCreateDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemRemovedDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemStatusDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;

@Service
public class ShoppingItemApplicationService {

    private final ShoppingItemDomainService shoppingItemDomainService;

    public ShoppingItemApplicationService(ShoppingItemDomainService shoppingItemDomainService) {
        this.shoppingItemDomainService = shoppingItemDomainService;
    }

    public ShoppingItemListDto listShoppingItems(ShoppingItemStatusDto status, List<LifeAreaDto> areas, UUID project) {
        return shoppingItemDomainService.listShoppingItems(status, areas, project);
    }

    public List<String> listCategories(List<LifeAreaDto> areas) {
        return shoppingItemDomainService.listCategories(areas);
    }

    public ShoppingItemDto getShoppingItem(UUID id) {
        return shoppingItemDomainService.getShoppingItem(id);
    }

    public ShoppingItemDto createShoppingItem(ShoppingItemCreateDto create) {
        return shoppingItemDomainService.createShoppingItem(create);
    }

    public ShoppingItemDto updateShoppingItem(UUID id, ShoppingItemUpdateDto update) {
        return shoppingItemDomainService.updateShoppingItem(id, update);
    }

    public ShoppingItemDto buyShoppingItem(UUID id) {
        return shoppingItemDomainService.buyShoppingItem(id);
    }

    public ShoppingItemDto reopenShoppingItem(UUID id) {
        return shoppingItemDomainService.reopenShoppingItem(id);
    }

    public ShoppingItemDto removeShoppingItem(UUID id) {
        return shoppingItemDomainService.removeShoppingItem(id);
    }

    public ShoppingItemRemovedDto removeBoughtShoppingItems(List<LifeAreaDto> areas) {
        return shoppingItemDomainService.removeBoughtShoppingItems(areas);
    }
}
