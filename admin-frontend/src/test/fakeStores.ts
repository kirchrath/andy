import { vi } from 'vitest';

import type { AndyAdminClient, TenantDto, TenantListDto, TenantListItemDto } from '../api';
import { RootStore } from '../stores';

export const TENANT_ID = '6f1c2a5e-0d7b-4c1e-9a43-2b8f5d3e7c10';

export const TENANT: TenantDto = {
  data: {
    name: 'Family Example',
    maxFileSizeBytes: 10485760,
    ollamaAllowed: false,
    ownerEmail: 'owner@example.test',
    note: 'Pilot tenant',
    status: 'ACTIVE',
  },
  audit: {
    createdDate: '2026-12-01T08:00:00Z',
    lastModifiedDate: '2026-12-02T09:30:00Z',
    createdBy: 'system',
    lastModifiedBy: 'system',
    version: 2,
  },
};

export const TENANT_ITEM: TenantListItemDto = {
  id: TENANT_ID,
  name: 'Family Example',
  ownerEmail: 'owner@example.test',
  status: 'ACTIVE',
};

export const TENANT_LIST: TenantListDto = { items: [TENANT_ITEM], totalPages: 1, totalCount: 1 };

export function withStatus(status: TenantDto['data']['status'], deleteAfter?: string): TenantDto {
  return {
    ...TENANT,
    data: { ...TENANT.data, status, ...(deleteAfter === undefined ? {} : { deleteAfter }) },
  };
}

export type Answer = { data: unknown; error: undefined; response: Response };

export function respond(data: unknown, status = 200): Promise<Answer> {
  return Promise.resolve({
    data: status < 300 ? data : undefined,
    error: undefined,
    response: new Response(null, { status }),
  });
}

/** A client of andy-admin whose methods answer with the given tenants; tests replace single answers. */
export function fakeAndyAdminClient(list: TenantListDto = TENANT_LIST, tenant: TenantDto = TENANT) {
  const GET = vi.fn((path: string) => respond(path === '/tenants' ? list : tenant));
  const POST = vi.fn((path: string) => respond(path === '/tenants' ? { id: TENANT_ID } : tenant));
  const PUT = vi.fn(() => respond(tenant));
  return { GET, POST, PUT, client: { GET, POST, PUT } as unknown as AndyAdminClient };
}

export function fakeRootStore(andyAdmin = fakeAndyAdminClient()) {
  return { rootStore: new RootStore({ andyAdminClient: andyAdmin.client }), andyAdmin };
}
