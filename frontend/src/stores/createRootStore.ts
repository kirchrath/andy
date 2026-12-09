import {
  createAndyClient,
  createAndyAlertClient,
  createAndyAlertPushConnector,
  createAndyAppointmentClient,
  createAndyAppointmentPushConnector,
  createAndyCoreClient,
  createAndyCorePushConnector,
  createAndyGraphClient,
  createAndyKafkaClient,
  createAndyMailClient,
  createAndyNoteClient,
  createAndyNotePushConnector,
  createAndyProjectClient,
  createAndyProjectPushConnector,
  createAndyTaskClient,
  createAndyTaskPushConnector,
  type TokenSource,
} from '../api';
import { browserNotifier, shellBridge } from '../services';
import { RootStore } from './RootStore';
import { TenantStore } from './TenantStore';
import { translate } from './translate';

/** The store of the tenants, which the app needs before it knows its tenant. */
export function createTenantStore(tokenSource: TokenSource, env: ImportMetaEnv = import.meta.env): TenantStore {
  return new TenantStore(createAndyClient(env.VITE_ANDY_URL, tokenSource));
}

export function createRootStore(
  tokenSource: TokenSource,
  tenantStore: TenantStore,
  tenantId: string,
  env: ImportMetaEnv = import.meta.env,
): RootStore {
  return new RootStore({
    tenantStore,
    tenantId,
    andyCoreClient: createAndyCoreClient(env.VITE_ANDY_CORE_URL, tokenSource),
    connectAndyCorePush: createAndyCorePushConnector(env.VITE_ANDY_CORE_URL, tokenSource),
    andyTaskClient: createAndyTaskClient(env.VITE_ANDY_TASK_URL, tokenSource),
    connectAndyTaskPush: createAndyTaskPushConnector(env.VITE_ANDY_TASK_URL, tokenSource),
    andyAlertClient: createAndyAlertClient(env.VITE_ANDY_ALERT_URL, tokenSource),
    connectAndyAlertPush: createAndyAlertPushConnector(env.VITE_ANDY_ALERT_URL, tokenSource),
    andyNoteClient: createAndyNoteClient(env.VITE_ANDY_NOTE_URL, tokenSource),
    connectAndyNotePush: createAndyNotePushConnector(env.VITE_ANDY_NOTE_URL, tokenSource),
    andyAppointmentClient: createAndyAppointmentClient(env.VITE_ANDY_APPOINTMENT_URL, tokenSource),
    connectAndyAppointmentPush: createAndyAppointmentPushConnector(env.VITE_ANDY_APPOINTMENT_URL, tokenSource),
    andyProjectClient: createAndyProjectClient(env.VITE_ANDY_PROJECT_URL, tokenSource),
    connectAndyProjectPush: createAndyProjectPushConnector(env.VITE_ANDY_PROJECT_URL, tokenSource),
    andyKafkaClient: createAndyKafkaClient(env.VITE_ANDY_KAFKA_URL, tokenSource),
    andyGraphClient: createAndyGraphClient(env.VITE_ANDY_GRAPH_URL, tokenSource),
    andyMailClient: createAndyMailClient(env.VITE_ANDY_MAIL_URL, tokenSource),
    shell: shellBridge(),
    notifier: browserNotifier,
    translate,
  });
}
