import type { components } from './schema';

type Schemas = components['schemas'];

export type MailSettingListDto = Schemas['MailSettingListDto'];
export type MailAccountSettingListItemDto = Schemas['MailAccountSettingListItemDto'];
export type MailAccountSettingDataDto = Schemas['MailAccountSettingDataDto'];
export type MailDirectorySettingListItemDto = Schemas['MailDirectorySettingListItemDto'];
export type MailDirectorySettingDataDto = Schemas['MailDirectorySettingDataDto'];
export type MailTestResultDto = Schemas['MailTestResultDto'];
export type MailImportResultDto = Schemas['MailImportResultDto'];
