import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { InvoiceChangedDto } from './types';

/** Topic of the push messages of andy-invoice (see andy-invoice/README.md). */
export const INVOICES_TOPIC = '/topic/invoices';

export type AndyInvoicePushConnector = PushConnector<InvoiceChangedDto>;

export function createAndyInvoicePushConnector(baseUrl: string, tokenSource: TokenSource): AndyInvoicePushConnector {
  return createPushConnector<InvoiceChangedDto>(baseUrl, INVOICES_TOPIC, tokenSource);
}
