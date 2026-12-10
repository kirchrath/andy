package de.kirchrath.andy.shopping.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.shopping.config.ShoppingPushProperties;
import de.kirchrath.andy.shopping.dto.ShoppingItemChangedDto;
import de.kirchrath.andy.shopping.services.ShoppingItemChangedEvent;

/** Sends a signal to the members of the tenant once the change of an item is committed. */
@Component
public class ShoppingItemChangeNotifier {

    private final Push push;
    private final ShoppingPushProperties paths;

    public ShoppingItemChangeNotifier(Push push, ShoppingPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ShoppingItemChangedEvent event) {
        push.toTenant(paths.shopping(), new ShoppingItemChangedDto(event.item().id()));
    }
}
