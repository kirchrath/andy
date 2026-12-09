import { describe, expect, it } from 'vitest';

import { createRootStore, createTenantStore } from './createRootStore';
import { TenantStore } from './TenantStore';
import { AlertListStore } from './AlertListStore';
import { AlertStore } from './AlertStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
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
    const tenantStore = createTenantStore(tokenSource, { VITE_ANDY_URL: 'http://localhost:7091' } as ImportMetaEnv);

    // when
    const rootStore = createRootStore(tokenSource, tenantStore, 'tenant-1', {
      VITE_ANDY_CORE_URL: 'http://localhost:7081',
      VITE_ANDY_TASK_URL: 'http://localhost:7082',
      VITE_ANDY_ALERT_URL: 'http://localhost:7083',
      VITE_ANDY_NOTE_URL: 'http://localhost:7084',
      VITE_ANDY_APPOINTMENT_URL: 'http://localhost:7085',
      VITE_ANDY_PROJECT_URL: 'http://localhost:7087',
      VITE_ANDY_KAFKA_URL: 'http://localhost:7088',
      VITE_ANDY_GRAPH_URL: 'http://localhost:7089',
      VITE_ANDY_MAIL_URL: 'http://localhost:7086',
    } as ImportMetaEnv);

    // then
    expect(tenantStore).toBeInstanceOf(TenantStore);
    expect(rootStore.tenantStore).toBe(tenantStore);
    expect(rootStore.tenantId).toBe('tenant-1');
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
  });

  it('that creating the root store without environment should result into the vite environment', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const rootStore = createRootStore(tokenSource, createTenantStore(tokenSource), 'tenant-1');

    // then
    expect(rootStore.inboundEventStore).toBeInstanceOf(InboundEventStore);
  });
});
