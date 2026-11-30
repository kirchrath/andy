import type {
  AndyAlertClient,
  AndyAlertPushConnector,
  AndyAppointmentClient,
  AndyAppointmentPushConnector,
  AndyCoreClient,
  AndyCorePushConnector,
  AndyKafkaClient,
  AndyNoteClient,
  AndyNotePushConnector,
  AndyProjectClient,
  AndyProjectPushConnector,
  AndyTaskClient,
  AndyTaskPushConnector,
} from '../api';
import type { Notifier } from '../services';
import { AlertListStore } from './AlertListStore';
import { AlertNotificationStore } from './AlertNotificationStore';
import { AlertStore } from './AlertStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
import { ClusterListStore } from './ClusterListStore';
import { DueTaskStore } from './DueTaskStore';
import { InboundEventStore } from './InboundEventStore';
import { LifeAreaStore } from './LifeAreaStore';
import { NoteListStore } from './NoteListStore';
import { NoteStore } from './NoteStore';
import { ProjectCatalogStore } from './ProjectCatalogStore';
import { ProjectElementsStore } from './ProjectElementsStore';
import { ProjectListStore } from './ProjectListStore';
import { ProjectStore } from './ProjectStore';
import { TagSuggestionStore } from './TagSuggestionStore';
import { TaskListStore } from './TaskListStore';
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
  notifier: Notifier;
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
  readonly alertNotificationStore: AlertNotificationStore;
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
  readonly tagSuggestionStore: TagSuggestionStore;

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
    notifier,
  }: RootStoreDependencies) {
    this.lifeAreaStore = new LifeAreaStore();
    this.inboundEventStore = new InboundEventStore(andyCoreClient, connectAndyCorePush, this.lifeAreaStore);
    this.taskListStore = new TaskListStore(andyTaskClient, connectAndyTaskPush, this.lifeAreaStore);
    this.taskStore = new TaskStore(andyTaskClient);
    this.dueTaskStore = new DueTaskStore(andyTaskClient, connectAndyTaskPush, this.lifeAreaStore);
    this.alertListStore = new AlertListStore(andyAlertClient, connectAndyAlertPush, this.lifeAreaStore);
    this.alertStore = new AlertStore(andyAlertClient);
    this.alertNotificationStore = new AlertNotificationStore(
      andyAlertClient,
      connectAndyAlertPush,
      this.lifeAreaStore,
      notifier,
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
    this.tagSuggestionStore = new TagSuggestionStore({
      taskClient: andyTaskClient,
      noteClient: andyNoteClient,
      appointmentClient: andyAppointmentClient,
      alertClient: andyAlertClient,
    });
  }
}
