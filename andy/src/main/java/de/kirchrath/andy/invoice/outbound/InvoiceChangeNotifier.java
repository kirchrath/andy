package de.kirchrath.andy.invoice.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.invoice.config.InvoicePushProperties;
import de.kirchrath.andy.invoice.dto.InvoiceChangedDto;
import de.kirchrath.andy.invoice.services.InvoiceChangedEvent;
import de.kirchrath.andy.platform.api.Push;

/** Sends a signal to the members of the tenant once the change of an invoice is committed. */
@Component
public class InvoiceChangeNotifier {

    private final Push push;
    private final InvoicePushProperties paths;

    public InvoiceChangeNotifier(Push push, InvoicePushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(InvoiceChangedEvent event) {
        push.toTenant(paths.invoices(), new InvoiceChangedDto(event.invoice().id()));
    }
}
