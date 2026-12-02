package de.kirchrath.andy.shopping.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.shopping.dto.core.ShoppingItemEventDto;

@Service
public class CoreShoppingItemApplicationService {

    private final CoreShoppingItemDomainService coreShoppingItemDomainService;

    public CoreShoppingItemApplicationService(CoreShoppingItemDomainService coreShoppingItemDomainService) {
        this.coreShoppingItemDomainService = coreShoppingItemDomainService;
    }

    public void process(ShoppingItemEventDto event) {
        coreShoppingItemDomainService.process(event);
    }
}
