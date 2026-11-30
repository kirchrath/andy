/**
 * The settings API of andy-mail in the local edition. andy-mail has no OpenAPI file yet, so this is written by hand in the
 * format of openapi-typescript (see andy-core/schema.d.ts for the generated ones).
 */

type Empty = { headers: { [name: string]: unknown }; content?: never };
type Json<T> = { headers: { [name: string]: unknown }; content: { 'application/json': T } };
type NamePath = { query?: never; header?: never; path: { name: string }; cookie?: never };

export interface paths {
  '/settings/mail': {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get: { parameters: { query?: never; header?: never; path?: never; cookie?: never }; requestBody?: never; responses: { 200: Json<components['schemas']['MailSettingListDto']> } };
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  '/settings/mail/accounts/{name}': {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get?: never;
    put: { parameters: NamePath; requestBody: { content: { 'application/json': components['schemas']['MailAccountSettingDataDto'] } }; responses: { 204: Empty } };
    post?: never;
    delete: { parameters: NamePath; requestBody?: never; responses: { 204: Empty } };
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  '/settings/mail/accounts/{name}/test': {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get?: never;
    put?: never;
    post: { parameters: NamePath; requestBody?: never; responses: { 200: Json<components['schemas']['MailTestResultDto']> } };
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  '/settings/mail/directories/{name}': {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get?: never;
    put: { parameters: NamePath; requestBody: { content: { 'application/json': components['schemas']['MailDirectorySettingDataDto'] } }; responses: { 204: Empty } };
    post?: never;
    delete: { parameters: NamePath; requestBody?: never; responses: { 204: Empty } };
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  '/settings/secrets/{name}': {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get?: never;
    put: { parameters: NamePath; requestBody: { content: { 'application/json': components['schemas']['SecretValueDto'] } }; responses: { 204: Empty } };
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
}
export type webhooks = Record<string, never>;
export interface components {
  schemas: {
    LifeAreaDto: 'PERSONAL' | 'WORK';
    SecretValueDto: { value: string };
    MailAccountSettingDataDto: {
      username: string;
      host: string;
      /** Format: int32 */
      port: number;
      folder: string;
      area: components['schemas']['LifeAreaDto'];
    };
    MailAccountSettingListItemDto: {
      name: string;
      data: components['schemas']['MailAccountSettingDataDto'];
      passwordSet: boolean;
    };
    MailDirectorySettingDataDto: { path: string; area: components['schemas']['LifeAreaDto'] };
    MailDirectorySettingListItemDto: { name: string; data: components['schemas']['MailDirectorySettingDataDto'] };
    MailSettingListDto: {
      accounts: components['schemas']['MailAccountSettingListItemDto'][];
      directories: components['schemas']['MailDirectorySettingListItemDto'][];
    };
    MailTestResultDto: { ok: boolean; message: string };
  };
  responses: never;
  parameters: never;
  requestBodies: never;
  headers: never;
  pathItems: never;
}
export type $defs = Record<string, never>;
export type operations = Record<string, never>;
