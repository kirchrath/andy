import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

type TenantPrefix = '/t/{tenantId}';

type Operation = Record<string, unknown>;

/** An operation without the path parameter `tenantId`: the client of a tenant knows it already. */
type WithoutTenantParameter<O> = O extends { parameters: infer Parameters }
  ? Omit<O, 'parameters'> & {
      parameters: Omit<Parameters, 'path'> &
        (Parameters extends { path: infer P }
          ? Omit<P, 'tenantId'> extends infer Remaining
            ? // eslint-disable-next-line @typescript-eslint/no-empty-object-type -- tests for "no parameters left"
              {} extends Remaining
              ? { path?: never }
              : { path: Remaining }
            : never
          : unknown);
    }
  : O;

/** The paths below `/t/{tenantId}`, without that prefix and without its parameter. */
export type TenantPaths = {
  [Path in keyof paths as Path extends `${TenantPrefix}${infer Rest}` ? Rest : never]: {
    [Method in keyof paths[Path]]: paths[Path][Method] extends Operation
      ? WithoutTenantParameter<paths[Path][Method]>
      : paths[Path][Method];
  };
};

/** The client of one tenant: all paths are relative to `/t/<tenantId>`, so stores never handle the tenant themselves. */
export type AndyTenantClient = Client<TenantPaths>;

export function createAndyTenantClient(baseUrl: string, tenantId: string, tokenSource: TokenSource): AndyTenantClient {
  return createAuthorizedClient<TenantPaths>(`${baseUrl}/t/${tenantId}`, tokenSource);
}
