import type { components } from './schema';

type Schemas = components['schemas'];

export type ContractDto = Schemas['ContractDto'];
export type ContractDataDto = Schemas['ContractDataDto'];
export type ContractListDto = Schemas['ContractListDto'];
export type ContractListItemDto = Schemas['ContractListItemDto'];
export type ContractUpdateDto = Schemas['ContractUpdateDto'];
export type ContractChangedDto = Schemas['ContractChangedDto'];
export type ContractStatusDto = Schemas['ContractStatusDto'];
