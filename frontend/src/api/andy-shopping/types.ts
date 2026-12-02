import type { components } from './schema';

type Schemas = components['schemas'];

export type ShoppingItemDto = Schemas['ShoppingItemDto'];
export type ShoppingItemDataDto = Schemas['ShoppingItemDataDto'];
export type ShoppingItemListDto = Schemas['ShoppingItemListDto'];
export type ShoppingItemListItemDto = Schemas['ShoppingItemListItemDto'];
export type ShoppingItemCreateDto = Schemas['ShoppingItemCreateDto'];
export type ShoppingItemUpdateDto = Schemas['ShoppingItemUpdateDto'];
export type ShoppingItemChangedDto = Schemas['ShoppingItemChangedDto'];
export type ShoppingItemStatusDto = Schemas['ShoppingItemStatusDto'];
