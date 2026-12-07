import { describe, expect, it } from 'vitest';

import { createRootStore } from './createRootStore';
import { TenantCreateStore } from './TenantCreateStore';
import { TenantListStore } from './TenantListStore';
import { TenantStore } from './TenantStore';

describe('createRootStore', () => {
  it('that creating the root store should result into all stores, also with the vite environment', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const rootStore = createRootStore(tokenSource, { VITE_ANDY_ADMIN_URL: 'http://localhost:7092' } as ImportMetaEnv);
    const fromEnvironment = createRootStore(tokenSource);

    // then
    expect(rootStore.tenantListStore).toBeInstanceOf(TenantListStore);
    expect(rootStore.tenantStore).toBeInstanceOf(TenantStore);
    expect(rootStore.tenantCreateStore).toBeInstanceOf(TenantCreateStore);
    expect(fromEnvironment.tenantListStore).toBeInstanceOf(TenantListStore);
  });
});
