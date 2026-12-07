import type { AndyAdminClient } from '../api';
import { TenantCreateStore } from './TenantCreateStore';
import { TenantListStore } from './TenantListStore';
import { TenantStore } from './TenantStore';

export interface RootStoreDependencies {
  andyAdminClient: AndyAdminClient;
}

/** Creates all stores; components reach them through useStores(). */
export class RootStore {
  readonly tenantListStore: TenantListStore;
  readonly tenantStore: TenantStore;
  readonly tenantCreateStore: TenantCreateStore;

  constructor({ andyAdminClient }: RootStoreDependencies) {
    this.tenantListStore = new TenantListStore(andyAdminClient);
    this.tenantStore = new TenantStore(andyAdminClient);
    this.tenantCreateStore = new TenantCreateStore(andyAdminClient);
  }
}
