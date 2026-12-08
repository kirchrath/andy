package de.kirchrath.andy.contract.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.contract.config.ContractPushProperties;
import de.kirchrath.andy.contract.dto.ContractChangedDto;
import de.kirchrath.andy.contract.services.ContractChangedEvent;
import de.kirchrath.andy.platform.api.Push;

/** Sends a signal to the members of the tenant once the change of a contract is committed. */
@Component
public class ContractChangeNotifier {

    private final Push push;
    private final ContractPushProperties paths;

    public ContractChangeNotifier(Push push, ContractPushProperties paths) {
        this.push = push;
        this.paths = paths;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ContractChangedEvent event) {
        push.toTenant(paths.contracts(), new ContractChangedDto(event.contract().id()));
    }
}
