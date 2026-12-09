import type {
  AndyAlertClient,
  AndyAlertPushConnector,
  AndyAppointmentClient,
  AndyAppointmentPushConnector,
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
import type { TenantStore } from './TenantStore';
import { AlertListStore } from './AlertListStore';
import { AlertNotificationStore } from './AlertNotificationStore';
import { AppointmentReminderStore } from './AppointmentReminderStore';
import { AlertStore } from './AlertStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
import { ClusterListStore } from './ClusterListStore';
import { DueTaskStore } from './DueTaskStore';
import { EmailImportStore } from './EmailImportStore';
import { GraphStore } from './GraphStore';
import { InboundEventStore } from './InboundEventStore';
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
  /** The tenants of the user, loaded before the app starts. */
  tenantStore: TenantStore;
  /** The tenant this app runs for; it is part of every address. */
  tenantId: string;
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
  readonly tenantStore: TenantStore;
  readonly tenantId: string;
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

  constructor({
    tenantStore,
    tenantId,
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
    shell,
    notifier,
    translate,
  }: RootStoreDependencies) {
    this.tenantStore = tenantStore;
    this.tenantId = tenantId;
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
    });
  }
}
