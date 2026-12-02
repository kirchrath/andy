import {
  createAndyAlertClient,
  createAndyAlertPushConnector,
  createAndyAppointmentClient,
  createAndyAppointmentPushConnector,
  createAndyAskClient,
  createAskStreamer,
  createAndyCoreClient,
  createAndyCorePushConnector,
  createAndyGraphClient,
  createAndyInvoiceClient,
  createAndyInvoicePushConnector,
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
import { translate } from './translate';

export function createRootStore(tokenSource: TokenSource, env: ImportMetaEnv = import.meta.env): RootStore {
  return new RootStore({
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
    andyAskClient: createAndyAskClient(env.VITE_ANDY_ASK_URL, tokenSource),
    andyInvoiceClient: createAndyInvoiceClient(env.VITE_ANDY_INVOICE_URL, tokenSource),
    connectAndyInvoicePush: createAndyInvoicePushConnector(env.VITE_ANDY_INVOICE_URL, tokenSource),
    askStreamer: createAskStreamer(env.VITE_ANDY_ASK_URL, tokenSource),
    shell: shellBridge(),
    notifier: browserNotifier,
    translate,
  });
}
