import type { components } from './schema';

type Schemas = components['schemas'];

export type AskRequestDto = Schemas['AskRequestDto'];
export type AskMessageDto = Schemas['AskMessageDto'];
export type AskStatusDto = Schemas['AskStatusDto'];
export type AskSourceDto = Schemas['AskSourceDto'];
export type AskProposalDto = Schemas['AskProposalDto'];
export type AskProposalTypeDto = AskProposalDto['type'];
export type AskElementKindDto = AskSourceDto['kind'];
export type AskTextEventDto = Schemas['AskTextEventDto'];
export type AskStepEventDto = Schemas['AskStepEventDto'];
export type AskSourcesEventDto = Schemas['AskSourcesEventDto'];
export type AskProposalEventDto = Schemas['AskProposalEventDto'];
export type AskDoneEventDto = Schemas['AskDoneEventDto'];
export type AskErrorEventDto = Schemas['AskErrorEventDto'];
/** What the answer to a question consists of; discriminated by `type`. */
export type AskEvent =
  AskTextEventDto | AskStepEventDto | AskSourcesEventDto | AskProposalEventDto | AskDoneEventDto | AskErrorEventDto;
