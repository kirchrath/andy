import type { components } from './schema';

type Schemas = components['schemas'];

export type TenantListItemDto = Schemas['TenantListItemDto'];
export type TenantRoleDto = Schemas['TenantRoleDto'];

export type TaskDto = Schemas['TaskDto'];
export type TaskDataDto = Schemas['TaskDataDto'];
export type TaskListDto = Schemas['TaskListDto'];
export type TaskListItemDto = Schemas['TaskListItemDto'];
export type TaskUpdateDto = Schemas['TaskUpdateDto'];
export type TaskStatusDto = Schemas['TaskStatusDto'];
export type TaskPriorityDto = Schemas['TaskPriorityDto'];

export type NoteDto = Schemas['NoteDto'];
export type NoteDataDto = Schemas['NoteDataDto'];
export type NoteListDto = Schemas['NoteListDto'];
export type NoteListItemDto = Schemas['NoteListItemDto'];
export type NoteUpdateDto = Schemas['NoteUpdateDto'];
export type NoteStatusDto = Schemas['NoteStatusDto'];

export type AppointmentDto = Schemas['AppointmentDto'];
export type AppointmentDataDto = Schemas['AppointmentDataDto'];
export type AppointmentListDto = Schemas['AppointmentListDto'];
export type AppointmentListItemDto = Schemas['AppointmentListItemDto'];
export type AppointmentUpdateDto = Schemas['AppointmentUpdateDto'];
export type AppointmentStatusDto = Schemas['AppointmentStatusDto'];
export type AppointmentPeriodDto = Schemas['AppointmentPeriodDto'];

export type ProjectDto = Schemas['ProjectDto'];
export type ProjectDataDto = Schemas['ProjectDataDto'];
export type ProjectListDto = Schemas['ProjectListDto'];
export type ProjectListItemDto = Schemas['ProjectListItemDto'];
export type ProjectCreateDto = Schemas['ProjectCreateDto'];
export type ProjectUpdateDto = Schemas['ProjectUpdateDto'];
export type ProjectStatusDto = Schemas['ProjectStatusDto'];

export type InputCreateDto = Schemas['InputCreateDto'];
export type InputListDto = Schemas['InputListDto'];
export type InputListItemDto = Schemas['InputListItemDto'];
export type InputElementDto = Schemas['InputElementDto'];
export type InputStatusDto = Schemas['InputStatusDto'];

export type GraphDto = Schemas['GraphDto'];
export type GraphNodeDto = Schemas['GraphNodeDto'];
export type GraphEdgeDto = Schemas['GraphEdgeDto'];
export type NodeKindDto = Schemas['NodeKindDto'];
export type EdgeKindDto = Schemas['EdgeKindDto'];

/** The signal of a change on a topic of a tenant (the data is loaded by REST); `id` is missing for lists as a whole. */
export interface ChangedDto {
  id?: string;
}

export type ShoppingItemDto = Schemas['ShoppingItemDto'];
export type ShoppingItemDataDto = Schemas['ShoppingItemDataDto'];
export type ShoppingItemListDto = Schemas['ShoppingItemListDto'];

export type ContractDto = Schemas['ContractDto'];
export type ContractDataDto = Schemas['ContractDataDto'];
export type ContractContentDto = Schemas['ContractContentDto'];
export type ContractStatusDto = Schemas['ContractStatusDto'];
export type ContractIntervalDto = Schemas['ContractIntervalDto'];
export type NoticeUnitDto = Schemas['NoticeUnitDto'];

export type InvoiceDto = Schemas['InvoiceDto'];
export type InvoiceDataDto = Schemas['InvoiceDataDto'];
export type InvoiceContentDto = Schemas['InvoiceContentDto'];
export type InvoiceStatusDto = Schemas['InvoiceStatusDto'];

export type DocumentDto = Schemas['DocumentDto'];
export type DocumentOwnerTypeDto = Schemas['DocumentOwnerTypeDto'];
export type DocumentListDto = Schemas['DocumentListDto'];
export type ContractListDto = Schemas['ContractListDto'];
export type InvoiceListDto = Schemas['InvoiceListDto'];

export type AiSettingDto = Schemas['AiSettingDto'];
export type OAuthApplicationDto = Schemas['OAuthApplicationDto'];
export type OAuthApplicationUpdateDto = Schemas['OAuthApplicationUpdateDto'];
export type OAuthProviderDto = Schemas['OAuthProviderDto'];
export type AiSettingUpdateDto = Schemas['AiSettingUpdateDto'];
export type AiProviderTypeDto = Schemas['AiProviderTypeDto'];
export type AiTestResultDto = Schemas['AiTestResultDto'];
export type ElementTypeDto = Schemas['ElementTypeDto'];
export type ElementTypeSettingDto = Schemas['ElementTypeSettingDto'];

export type SourceDto = Schemas['SourceDto'];
export type SourceCreateDto = Schemas['SourceCreateDto'];
export type SourceUpdateDto = Schemas['SourceUpdateDto'];
export type SourceTypeDto = Schemas['SourceTypeDto'];
export type SourceTestResultDto = Schemas['SourceTestResultDto'];
export type SourceListDto = Schemas['SourceListDto'];

export type NotificationDto = Schemas['NotificationDto'];
export type NotificationKindDto = Schemas['NotificationKindDto'];
export type NotificationListDto = Schemas['NotificationListDto'];

export type TargetDto = Schemas['TargetDto'];
export type TargetCreateDto = Schemas['TargetCreateDto'];
export type TargetUpdateDto = Schemas['TargetUpdateDto'];
export type TargetTypeDto = Schemas['TargetTypeDto'];
export type TargetKindDto = Schemas['TargetKindDto'];
export type TargetListDto = Schemas['TargetListDto'];
export type TargetTestResultDto = Schemas['TargetTestResultDto'];

export type AskConversationDto = Schemas['AskConversationDto'];
export type AskConversationDetailDto = Schemas['AskConversationDetailDto'];
export type AskMessageDto = Schemas['AskMessageDto'];
export type AskSourceDto = Schemas['AskSourceDto'];
export type AskKindDto = Schemas['AskKindDto'];
export type AskRoleDto = Schemas['AskRoleDto'];

/** The data of the event `token` of the answer to a question. */
export interface AskTokenDto {
  text: string;
}
