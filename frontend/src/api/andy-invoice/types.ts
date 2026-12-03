import type { components } from './schema';

type Schemas = components['schemas'];

export type InvoiceDto = Schemas['InvoiceDto'];
export type InvoiceDataDto = Schemas['InvoiceDataDto'];
export type InvoiceListDto = Schemas['InvoiceListDto'];
export type InvoiceListItemDto = Schemas['InvoiceListItemDto'];
export type InvoiceUpdateDto = Schemas['InvoiceUpdateDto'];
export type InvoiceChangedDto = Schemas['InvoiceChangedDto'];
export type InvoiceStatusDto = Schemas['InvoiceStatusDto'];
