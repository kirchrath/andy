package de.kirchrath.andy.invoice.api;

import java.util.List;

/** Reads the invoices of the tenant of the context as events; implemented in the invoice module, used to build the graph anew. */
public interface InvoiceEventSource {

    List<InvoiceEventDto> events();
}
