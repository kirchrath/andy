import type { AndyPushConnector, AndyTenantClient, ContractDto, InvoiceDto, NotificationDto } from '../api';
import type { Notifier, WebPushBrowser } from '../services';
import type { TenantStore } from './TenantStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentReminderStore } from './AppointmentReminderStore';
import { AppointmentStore } from './AppointmentStore';
import { ContractStore } from './ContractStore';
import { DocumentStore } from './DocumentStore';
import { DueTaskStore } from './DueTaskStore';
import { GraphStore } from './GraphStore';
import { InputStore } from './InputStore';
import { InvoiceStore } from './InvoiceStore';
import { LiveListStore } from './LiveListStore';
import { NoteListStore } from './NoteListStore';
import { AiSettingStore } from './AiSettingStore';
import { AskStore } from './AskStore';
import { OAuthApplicationStore } from './OAuthApplicationStore';
import { ElementTypeStore } from './ElementTypeStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';
import { WebPushStore } from './WebPushStore';
import { NoteStore } from './NoteStore';
import { ProjectCatalogStore } from './ProjectCatalogStore';
import { ProjectElementsStore } from './ProjectElementsStore';
import { ProjectListStore } from './ProjectListStore';
import { ProjectStore } from './ProjectStore';
import { ShoppingStore } from './ShoppingStore';
import { TagSuggestionStore } from './TagSuggestionStore';
import { TaskListStore } from './TaskListStore';
import { SourceStore } from './SourceStore';
import { TargetStore } from './TargetStore';
import { TaskNotificationStore } from './TaskNotificationStore';
import type { Translate } from './translate';
import { TaskStore } from './TaskStore';

export interface RootStoreDependencies {
  /** The tenants of the user, loaded before the app starts. */
  tenantStore: TenantStore;
  /** The tenant this app runs for; it is part of every address. */
  tenantId: string;
  /** The client of andy for this tenant: its paths do not contain the tenant. */
  andyClient: AndyTenantClient;
  connectTaskPush: AndyPushConnector;
  connectNotePush: AndyPushConnector;
  connectAppointmentPush: AndyPushConnector;
  connectProjectPush: AndyPushConnector;
  connectInputPush: AndyPushConnector;
  connectShoppingPush: AndyPushConnector;
  connectContractPush: AndyPushConnector;
  connectInvoicePush: AndyPushConnector;
  connectNotificationPush: AndyPushConnector;
  notifier: Notifier;
  webPush: WebPushBrowser;
  translate: Translate;
}

/**
 * Creates and holds all MobX stores. Every communication with the backend (except OIDC) runs through a store
 * created here.
 */
export class RootStore {
  readonly tenantStore: TenantStore;
  readonly tenantId: string;
  readonly inputStore: InputStore;
  readonly taskListStore: TaskListStore;
  readonly taskStore: TaskStore;
  readonly dueTaskStore: DueTaskStore;
  readonly notificationSettingsStore: NotificationSettingsStore;
  readonly webPushStore: WebPushStore;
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
  readonly shoppingStore: ShoppingStore;
  readonly contractListStore: LiveListStore<ContractDto>;
  readonly contractStore: ContractStore;
  readonly invoiceListStore: LiveListStore<InvoiceDto>;
  readonly invoiceStore: InvoiceStore;
  readonly documentStore: DocumentStore;
  readonly notificationListStore: LiveListStore<NotificationDto>;
  readonly graphStore: GraphStore;
  readonly aiSettingStore: AiSettingStore;
  readonly askStore: AskStore;
  readonly oauthApplicationStore: OAuthApplicationStore;
  readonly sourceStore: SourceStore;
  readonly targetStore: TargetStore;
  readonly elementTypeStore: ElementTypeStore;
  readonly tagSuggestionStore: TagSuggestionStore;

  constructor({
    tenantStore,
    tenantId,
    andyClient,
    connectTaskPush,
    connectNotePush,
    connectAppointmentPush,
    connectProjectPush,
    connectInputPush,
    connectShoppingPush,
    connectContractPush,
    connectInvoicePush,
    connectNotificationPush,
    notifier,
    webPush,
    translate,
  }: RootStoreDependencies) {
    this.tenantStore = tenantStore;
    this.tenantId = tenantId;
    this.inputStore = new InputStore(andyClient, connectInputPush);
    this.taskListStore = new TaskListStore(andyClient, connectTaskPush);
    this.taskStore = new TaskStore(andyClient);
    this.dueTaskStore = new DueTaskStore(andyClient, connectTaskPush);
    this.notificationSettingsStore = new NotificationSettingsStore(notifier);
    this.webPushStore = new WebPushStore(andyClient, webPush, notifier);
    this.taskNotificationStore = new TaskNotificationStore(
      andyClient,
      connectTaskPush,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.appointmentReminderStore = new AppointmentReminderStore(
      andyClient,
      connectAppointmentPush,
      notifier,
      this.notificationSettingsStore,
      translate,
    );
    this.noteListStore = new NoteListStore(andyClient, connectNotePush);
    this.noteStore = new NoteStore(andyClient);
    this.appointmentListStore = new AppointmentListStore(andyClient, connectAppointmentPush);
    this.appointmentMonthStore = new AppointmentMonthStore(andyClient, connectAppointmentPush);
    this.appointmentStore = new AppointmentStore(andyClient);
    this.projectCatalogStore = new ProjectCatalogStore(andyClient, connectProjectPush);
    this.projectListStore = new ProjectListStore(andyClient, connectProjectPush);
    this.projectStore = new ProjectStore(andyClient);
    this.projectElementsStore = new ProjectElementsStore(andyClient);
    this.shoppingStore = new ShoppingStore(andyClient, connectShoppingPush);
    this.contractListStore = new LiveListStore(
      async () => (await andyClient.GET('/contracts')).data?.items,
      connectContractPush,
    );
    this.contractStore = new ContractStore(andyClient);
    this.invoiceListStore = new LiveListStore(
      async () => (await andyClient.GET('/invoices')).data?.items,
      connectInvoicePush,
    );
    this.invoiceStore = new InvoiceStore(andyClient);
    this.documentStore = new DocumentStore(andyClient);
    this.notificationListStore = new LiveListStore(
      async () => (await andyClient.GET('/notifications')).data?.items,
      connectNotificationPush,
    );
    this.graphStore = new GraphStore(andyClient);
    this.aiSettingStore = new AiSettingStore(andyClient);
    this.askStore = new AskStore(andyClient);
    this.oauthApplicationStore = new OAuthApplicationStore(andyClient);
    this.sourceStore = new SourceStore(andyClient);
    this.targetStore = new TargetStore(andyClient);
    this.elementTypeStore = new ElementTypeStore(andyClient);
    this.tagSuggestionStore = new TagSuggestionStore(andyClient);
  }
}
