import type { components } from './schema';

type Schemas = components['schemas'];

export type GraphDto = Schemas['GraphDto'];
export type GraphNodeDto = Schemas['GraphNodeDto'];
export type GraphEdgeDto = Schemas['GraphEdgeDto'];
export type NodeKindDto = Schemas['GraphNodeDto']['kind'];
