import { describe, expect, it } from 'vitest';

import { createRootStore } from './createRootStore';
import { AlertListStore } from './AlertListStore';
import { AlertStore } from './AlertStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
import { AskStore } from './AskStore';
import { InvoiceListStore } from './InvoiceListStore';
import { InvoiceStore } from './InvoiceStore';
import { InboundEventStore } from './InboundEventStore';
import { NoteListStore } from './NoteListStore';
import { NoteStore } from './NoteStore';
import { ProjectCatalogStore } from './ProjectCatalogStore';
import { ProjectElementsStore } from './ProjectElementsStore';
import { ProjectListStore } from './ProjectListStore';
import { ProjectStore } from './ProjectStore';
import { TaskListStore } from './TaskListStore';
import { TaskStore } from './TaskStore';

describe('createRootStore', () => {
  it('that creating the root store should result into all stores', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const rootStore = createRootStore(tokenSource, {
      VITE_ANDY_CORE_URL: 'http://localhost:7081',
      VITE_ANDY_TASK_URL: 'http://localhost:7082',
      VITE_ANDY_ALERT_URL: 'http://localhost:7083',
      VITE_ANDY_NOTE_URL: 'http://localhost:7084',
      VITE_ANDY_APPOINTMENT_URL: 'http://localhost:7085',
      VITE_ANDY_PROJECT_URL: 'http://localhost:7087',
      VITE_ANDY_KAFKA_URL: 'http://localhost:7088',
      VITE_ANDY_GRAPH_URL: 'http://localhost:7089',
      VITE_ANDY_MAIL_URL: 'http://localhost:7086',
      VITE_ANDY_ASK_URL: 'http://localhost:7091',
      VITE_ANDY_INVOICE_URL: 'http://localhost:7092',
      VITE_ANDY_CONTRACT_URL: 'http://localhost:7093',
      VITE_ANDY_SHOPPING_URL: 'http://localhost:7094',
    } as ImportMetaEnv);

    // then
    expect(rootStore.inboundEventStore).toBeInstanceOf(InboundEventStore);
    expect(rootStore.taskListStore).toBeInstanceOf(TaskListStore);
    expect(rootStore.taskStore).toBeInstanceOf(TaskStore);
    expect(rootStore.alertListStore).toBeInstanceOf(AlertListStore);
    expect(rootStore.alertStore).toBeInstanceOf(AlertStore);
    expect(rootStore.noteListStore).toBeInstanceOf(NoteListStore);
    expect(rootStore.noteStore).toBeInstanceOf(NoteStore);
    expect(rootStore.appointmentListStore).toBeInstanceOf(AppointmentListStore);
    expect(rootStore.appointmentMonthStore).toBeInstanceOf(AppointmentMonthStore);
    expect(rootStore.appointmentStore).toBeInstanceOf(AppointmentStore);
    expect(rootStore.projectCatalogStore).toBeInstanceOf(ProjectCatalogStore);
    expect(rootStore.projectListStore).toBeInstanceOf(ProjectListStore);
    expect(rootStore.projectStore).toBeInstanceOf(ProjectStore);
    expect(rootStore.projectElementsStore).toBeInstanceOf(ProjectElementsStore);
    expect(rootStore.askStore).toBeInstanceOf(AskStore);
    expect(rootStore.invoiceListStore).toBeInstanceOf(InvoiceListStore);
    expect(rootStore.invoiceStore).toBeInstanceOf(InvoiceStore);
  });

  it('that creating the root store without environment should result into the vite environment', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const rootStore = createRootStore(tokenSource);

    // then
    expect(rootStore.inboundEventStore).toBeInstanceOf(InboundEventStore);
  });
});
