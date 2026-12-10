import type { components } from './schema';

type Schemas = components['schemas'];

export type TenantDto = Schemas['TenantDto'];
export type TenantDataDto = Schemas['TenantDataDto'];
export type TenantListDto = Schemas['TenantListDto'];
export type TenantListItemDto = Schemas['TenantListItemDto'];
export type TenantCreateDto = Schemas['TenantCreateDto'];
export type TenantUpdateDto = Schemas['TenantUpdateDto'];
export type TenantStatusDto = Schemas['TenantStatusDto'];
