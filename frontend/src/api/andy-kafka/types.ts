import type { components } from './schema';

type Schemas = components['schemas'];

export type ClusterDto = Schemas['ClusterDto'];
export type ClusterListDto = Schemas['ClusterListDto'];
export type ClusterEnabledDto = Schemas['ClusterEnabledDto'];
export type ClusterStatusDto = Schemas['ClusterStatusDto'];
