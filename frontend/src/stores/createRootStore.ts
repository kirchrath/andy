import { isLocalMode } from '../auth';
import {
  createAndyClient,
  createAndyLocalClient,
  createAndyPushConnector,
  createAndyTenantClient,
  PUSH_PATHS,
  type TokenSource,
} from '../api';
import { browserNotifier, browserWebPush } from '../services';
import { RootStore } from './RootStore';
import { TenantStore } from './TenantStore';
import { translate } from './translate';

/** The store of the tenants, which the app needs before it knows its tenant. */
export function createTenantStore(tokenSource: TokenSource, env: ImportMetaEnv = import.meta.env): TenantStore {
  return new TenantStore(
    createAndyClient(env.VITE_ANDY_URL, tokenSource),
    isLocalMode(env) ? createAndyLocalClient(env.VITE_ANDY_URL, tokenSource) : undefined,
  );
}

export function createRootStore(
  tokenSource: TokenSource,
  tenantStore: TenantStore,
  tenantId: string,
  env: ImportMetaEnv = import.meta.env,
): RootStore {
  const connect = (path: keyof typeof PUSH_PATHS) =>
    createAndyPushConnector(env.VITE_ANDY_URL, tenantId, PUSH_PATHS[path], tokenSource);
  return new RootStore({
    tenantStore,
    tenantId,
    andyClient: createAndyTenantClient(env.VITE_ANDY_URL, tenantId, tokenSource),
    connectTaskPush: connect('tasks'),
    connectNotePush: connect('notes'),
    connectAppointmentPush: connect('appointments'),
    connectProjectPush: connect('projects'),
    connectInputPush: connect('inputs'),
    connectShoppingPush: connect('shopping'),
    connectContractPush: connect('contracts'),
    connectInvoicePush: connect('invoices'),
    connectNotificationPush: connect('notifications'),
    notifier: browserNotifier,
    webPush: browserWebPush,
    translate,
  });
}
