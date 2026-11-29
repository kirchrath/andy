import type { components } from './schema';

type Schemas = components['schemas'];

export type ProjectDto = Schemas['ProjectDto'];
export type ProjectDataDto = Schemas['ProjectDataDto'];
export type ProjectListDto = Schemas['ProjectListDto'];
export type ProjectListItemDto = Schemas['ProjectListItemDto'];
export type ProjectCreateDto = Schemas['ProjectCreateDto'];
export type ProjectUpdateDto = Schemas['ProjectUpdateDto'];
export type ProjectChangedDto = Schemas['ProjectChangedDto'];
export type ProjectStatusDto = Schemas['ProjectStatusDto'];
