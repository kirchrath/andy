import { useState } from 'react';

import type { TokenSource } from '../api';
import { App } from '../App';
import { createRootStore, type TenantStore } from '../stores';

interface TenantAppProps {
  tokenSource: TokenSource;
  tenantStore: TenantStore;
  tenantId: string;
}

/** The app of one tenant; its stores are created once, although the gate renders again whenever the tenants change. */
export function TenantApp({ tokenSource, tenantStore, tenantId }: TenantAppProps) {
  const [rootStore] = useState(() => createRootStore(tokenSource, tenantStore, tenantId));
  return <App rootStore={rootStore} />;
}
