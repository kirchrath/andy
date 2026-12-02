import type {
  AndyAlertClient,
  AndyAlertPushConnector,
  AndyAppointmentClient,
  AndyAppointmentPushConnector,
  AndyAskClient,
  AndyContractClient,
  AndyContractPushConnector,
  AndyShoppingClient,
  AndyShoppingPushConnector,
  AndyInvoiceClient,
  AndyInvoicePushConnector,
  AskStreamer,
  AndyCoreClient,
  AndyCorePushConnector,
  AndyGraphClient,
  AndyKafkaClient,
  AndyMailClient,
  AndyNoteClient,
  AndyNotePushConnector,
  AndyProjectClient,
  AndyProjectPushConnector,
  AndyTaskClient,
  AndyTaskPushConnector,
} from '../api';
import type { Notifier, ShellBridge } from '../services';
import { AlertListStore } from './AlertListStore';
import { AlertNotificationStore } from './AlertNotificationStore';
import { AppointmentReminderStore } from './AppointmentReminderStore';
import { AlertStore } from './AlertStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
import { AskProposalExecutor } from './AskProposalExecutor';
import { AskStore } from './AskStore';
import { ClusterListStore } from './ClusterListStore';
import { DueTaskStore } from './DueTaskStore';
import { EmailImportStore } from './EmailImportStore';
import { GraphStore } from './GraphStore';
import { InboundEventStore } from './InboundEventStore';
import { ShoppingItemStore } from './ShoppingItemStore';
import { ShoppingListStore } from './ShoppingListStore';
import { ContractListStore } from './ContractListStore';
import { ContractNotificationStore } from './ContractNotificationStore';
import { ContractStore } from './ContractStore';
import { InvoiceListStore } from './InvoiceListStore';
import { InvoiceNotificationStore } from './InvoiceNotificationStore';
import { InvoiceStore } from './InvoiceStore';
import { LifeAreaStore } from './LifeAreaStore';
import { NoteListStore } from './NoteListStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';
import { NoteStore } from './NoteStore';
import { ProjectCatalogStore } from './ProjectCatalogStore';
import { ProjectElementsStore } from './ProjectElementsStore';
import { ProjectListStore } from './ProjectListStore';
import { ProjectStore } from './ProjectStore';
import { SettingsStore } from './SettingsStore';
import { TagSuggestionStore } from './TagSuggestionStore';
import { TaskListStore } from './TaskListStore';
import { TaskNotificationStore } from './TaskNotificationStore';
import type { Translate } from './translate';
import { TaskStore } from './TaskStore';

export interface RootStoreDependencies {
  andyCoreClient: AndyCoreClient;
  connectAndyCorePush: AndyCorePushConnector;
  andyTaskClient: AndyTaskClient;
  connectAndyTaskPush: AndyTaskPushConnector;
  andyAlertClient: AndyAlertClient;
  connectAndyAlertPush: AndyAlertPushConnector;
  andyNoteClient: AndyNoteClient;
  connectAndyNotePush: AndyNotePushConnector;
  andyAppointmentClient: AndyAppointmentClient;
  connectAndyAppointmentPush: AndyAppointmentPushConnector;
  andyProjectClient: AndyProjectClient;
  connectAndyProjectPush: AndyProjectPushConnector;
  andyKafkaClient: AndyKafkaClient;
  andyGraphClient: AndyGraphClient;
  andyMailClient: AndyMailClient;
  andyAskClient: AndyAskClient;
  andyInvoiceClient: AndyInvoiceClient;
  connectAndyInvoicePush: AndyInvoicePushConnector;
  andyContractClient: AndyContractClient;
  connectAndyContractPush: AndyContractPushConnector;
  andyShoppingClient: AndyShoppingClient;
  connectAndyShoppingPush: AndyShoppingPushConnector;
  /** Asks a question of Andy; the answer streams in (`fetch`, not the client). */
  askStreamer: AskStreamer;
  /** The desktop shell, if the page runs inside it. */
  shell?: ShellBridge | undefined;
  notifier: Notifier;
  translate: Translate;
}

/**
 * Creates and holds all MobX stores. Every communication with a backend (except OIDC) runs through a store
 * created here.
 */
export class RootStore {
  readonly lifeAreaStore: LifeAreaStore;
  readonly inboundEventStore: InboundEventStore;
  readonly taskListStore: TaskListStore;
  readonly taskStore: TaskStore;
  readonly dueTaskStore: DueTaskStore;
  readonly alertListStore: AlertListStore;
  readonly alertStore: AlertStore;
  readonly notificationSettingsStore: NotificationSettingsStore;
  readonly alertNotificationStore: AlertNotificationStore;
  readonly taskNotificationStore: TaskNotificationStore;
  readonly appointmentReminderStore: AppointmentReminderStore;
  readonly noteListStore: NoteListStore;
  readonly noteStore: NoteStore;
  readonly appointmentListStore: AppointmentListStore;
  readonly appointmentMonthStore: AppointmentMonthStore;
  readonly appointmentStore: AppointmentStore;
  readonly projectCatalogStore: ProjectCatalogStore;
  readonly projectListStore: ProjectListStore;
  readonly projectStore: ProjectStore;
  readonly projectElementsStore: ProjectElementsStore;
  readonly clusterListStore: ClusterListStore;
  readonly settingsStore: SettingsStore;
  readonly emailImportStore: EmailImportStore;
  readonly graphStore: GraphStore;
  readonly tagSuggestionStore: TagSuggestionStore;
  readonly askStore: AskStore;
  readonly invoiceListStore: InvoiceListStore;
  readonly invoiceStore: InvoiceStore;
  readonly invoiceNotificationStore: InvoiceNotificationStore;
  readonly contractListStore: ContractListStore;
  readonly contractStore: ContractStore;
  readonly contractNotificationStore: ContractNotificationStore;
  readonly shoppingListStore: ShoppingListStore;
  readonly shoppingItemStore: ShoppingItemStore;

  constructor({
    andyCoreClient,
    connectAndyCorePush,
    andyTaskClient,
    connectAndyTaskPush,
    andyAlertClient,
    connectAndyAlertPush,
    andyNoteClient,
    connectAndyNotePush,
    andyAppointmentClient,
    connectAndyAppointmentPush,
    andyProjectClient,
    connectAndyProjectPush,
    andyKafkaClient,
    andyGraphClient,
    andyMailClient,
    andyAskClient,
    andyInvoiceClient,
    connectAndyInvoicePush,
    andyContractClient,
    connectAndyContractPush,
    andyShoppingClient,
    connectAndyShoppingPush,
    askStreamer,
    shell,
    notifier,
    translate,
  }: RootStoreDependencies) {
    this.lifeAreaStore = new LifeAreaStore();
    this.inboundEventStore = new InboundEventStore(andyCoreClient, connectAndyCorePush, this.lifeAreaStore);
    this.taskListStore = new TaskListStore(andyTaskClient, connectAndyTaskPush, this.lifeAreaStore);
    this.taskStore = new TaskStore(andyTaskClient);
    this.dueTaskStore = new DueTaskStore(andyTaskClient, connectAndyTaskPush, this.lifeAreaStore);
    this.alertListStore = new AlertListStore(andyAlertClient, connectAndyAlertPush, this.lifeAreaStore);
    this.alertStore = new AlertStore(andyAlertClient);
    this.notificationSettingsStore = new NotificationSettingsStore(notifier);
    this.alertNotificationStore = new AlertNotificationStore(
      andyAlertClient,
      connectAndyAlertPush,
      this.lifeAreaStore,
      notifier,
      this.notificationSettingsStore,
    );
    this.taskNotificationStore = new TaskNotificationStore(
      andyTaskClient,
      connectAndyTaskPush,
      this.lifeAreaStore,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.appointmentReminderStore = new AppointmentReminderStore(
      andyAppointmentClient,
      connectAndyAppointmentPush,
      this.lifeAreaStore,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.noteListStore = new NoteListStore(andyNoteClient, connectAndyNotePush, this.lifeAreaStore);
    this.noteStore = new NoteStore(andyNoteClient);
    this.appointmentListStore = new AppointmentListStore(
      andyAppointmentClient,
      connectAndyAppointmentPush,
      this.lifeAreaStore,
    );
    this.appointmentMonthStore = new AppointmentMonthStore(
      andyAppointmentClient,
      connectAndyAppointmentPush,
      this.lifeAreaStore,
    );
    this.appointmentStore = new AppointmentStore(andyAppointmentClient);
    this.projectCatalogStore = new ProjectCatalogStore(andyProjectClient, connectAndyProjectPush);
    this.projectListStore = new ProjectListStore(andyProjectClient, connectAndyProjectPush, this.lifeAreaStore);
    this.projectStore = new ProjectStore(andyProjectClient);
    this.projectElementsStore = new ProjectElementsStore(
      andyTaskClient,
      andyAppointmentClient,
      andyNoteClient,
      andyAlertClient,
    );
    this.clusterListStore = new ClusterListStore(andyKafkaClient, this.lifeAreaStore);
    this.settingsStore = new SettingsStore(andyCoreClient, andyMailClient, shell);
    this.emailImportStore = new EmailImportStore(andyMailClient, this.lifeAreaStore);
    this.graphStore = new GraphStore(andyGraphClient, this.lifeAreaStore);
    this.tagSuggestionStore = new TagSuggestionStore({
      taskClient: andyTaskClient,
      noteClient: andyNoteClient,
      appointmentClient: andyAppointmentClient,
      alertClient: andyAlertClient,
      invoiceClient: andyInvoiceClient,
      contractClient: andyContractClient,
    });
    this.invoiceListStore = new InvoiceListStore(andyInvoiceClient, connectAndyInvoicePush, this.lifeAreaStore);
    this.invoiceStore = new InvoiceStore(andyInvoiceClient);
    this.invoiceNotificationStore = new InvoiceNotificationStore(
      andyInvoiceClient,
      connectAndyInvoicePush,
      this.lifeAreaStore,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.contractListStore = new ContractListStore(andyContractClient, connectAndyContractPush, this.lifeAreaStore);
    this.contractStore = new ContractStore(andyContractClient);
    this.contractNotificationStore = new ContractNotificationStore(
      andyContractClient,
      connectAndyContractPush,
      this.lifeAreaStore,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.shoppingListStore = new ShoppingListStore(andyShoppingClient, connectAndyShoppingPush, this.lifeAreaStore);
    this.shoppingItemStore = new ShoppingItemStore(andyShoppingClient);
    this.askStore = new AskStore(
      andyAskClient,
      askStreamer,
      new AskProposalExecutor({
        core: andyCoreClient,
        task: andyTaskClient,
        note: andyNoteClient,
        appointment: andyAppointmentClient,
        alert: andyAlertClient,
        shopping: andyShoppingClient,
      }),
      this.lifeAreaStore,
    );
  }
}
