import { describe, expect, it } from 'vitest';

import { TargetStore } from './TargetStore';
import { SourceStore } from './SourceStore';
import { AiSettingStore } from './AiSettingStore';
import { OAuthApplicationStore } from './OAuthApplicationStore';
import { ElementTypeStore } from './ElementTypeStore';
import { ContractStore } from './ContractStore';
import { DocumentStore } from './DocumentStore';
import { InvoiceStore } from './InvoiceStore';
import { LiveListStore } from './LiveListStore';
import { createRootStore, createTenantStore } from './createRootStore';
import { TenantStore } from './TenantStore';
import { AppointmentListStore } from './AppointmentListStore';
import { AppointmentMonthStore } from './AppointmentMonthStore';
import { AppointmentStore } from './AppointmentStore';
import { GraphStore } from './GraphStore';
import { InputStore } from './InputStore';
import { NoteListStore } from './NoteListStore';
import { NoteStore } from './NoteStore';
import { ProjectCatalogStore } from './ProjectCatalogStore';
import { ProjectElementsStore } from './ProjectElementsStore';
import { ProjectListStore } from './ProjectListStore';
import { ProjectStore } from './ProjectStore';
import { ShoppingStore } from './ShoppingStore';
import { TaskListStore } from './TaskListStore';
import { TaskStore } from './TaskStore';

describe('createTenantStore', () => {
  it('that the local edition should result into a store that manages the tenants and the server into one that does not', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const local = createTenantStore(tokenSource, {
      VITE_ANDY_URL: '/api/andy',
      VITE_AUTH_MODE: 'local',
    } as ImportMetaEnv);
    const server = createTenantStore(tokenSource, { VITE_ANDY_URL: '/api/andy' } as ImportMetaEnv);

    // then
    expect(local.manageable).toBe(true);
    expect(server.manageable).toBe(false);
  });
});

describe('createRootStore', () => {
  it('that creating the root store should result into all stores', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };
    const tenantStore = createTenantStore(tokenSource, { VITE_ANDY_URL: 'http://localhost:7091' } as ImportMetaEnv);

    // when
    const rootStore = createRootStore(tokenSource, tenantStore, 'tenant-1', {
      VITE_ANDY_URL: 'http://localhost:7091',
    } as ImportMetaEnv);

    // then
    expect(tenantStore).toBeInstanceOf(TenantStore);
    expect(rootStore.tenantStore).toBe(tenantStore);
    expect(rootStore.tenantId).toBe('tenant-1');
    expect(rootStore.inputStore).toBeInstanceOf(InputStore);
    expect(rootStore.taskListStore).toBeInstanceOf(TaskListStore);
    expect(rootStore.taskStore).toBeInstanceOf(TaskStore);
    expect(rootStore.noteListStore).toBeInstanceOf(NoteListStore);
    expect(rootStore.noteStore).toBeInstanceOf(NoteStore);
    expect(rootStore.appointmentListStore).toBeInstanceOf(AppointmentListStore);
    expect(rootStore.appointmentMonthStore).toBeInstanceOf(AppointmentMonthStore);
    expect(rootStore.appointmentStore).toBeInstanceOf(AppointmentStore);
    expect(rootStore.projectCatalogStore).toBeInstanceOf(ProjectCatalogStore);
    expect(rootStore.projectListStore).toBeInstanceOf(ProjectListStore);
    expect(rootStore.projectStore).toBeInstanceOf(ProjectStore);
    expect(rootStore.projectElementsStore).toBeInstanceOf(ProjectElementsStore);
    expect(rootStore.shoppingStore).toBeInstanceOf(ShoppingStore);
    expect(rootStore.contractListStore).toBeInstanceOf(LiveListStore);
    expect(rootStore.contractStore).toBeInstanceOf(ContractStore);
    expect(rootStore.invoiceListStore).toBeInstanceOf(LiveListStore);
    expect(rootStore.invoiceStore).toBeInstanceOf(InvoiceStore);
    expect(rootStore.aiSettingStore).toBeInstanceOf(AiSettingStore);
    expect(rootStore.oauthApplicationStore).toBeInstanceOf(OAuthApplicationStore);
    expect(rootStore.elementTypeStore).toBeInstanceOf(ElementTypeStore);
    expect(rootStore.sourceStore).toBeInstanceOf(SourceStore);
    expect(rootStore.notificationListStore).toBeInstanceOf(LiveListStore);
    expect(rootStore.targetStore).toBeInstanceOf(TargetStore);
    expect(rootStore.documentStore).toBeInstanceOf(DocumentStore);
    expect(rootStore.graphStore).toBeInstanceOf(GraphStore);
  });

  it('that creating the root store without environment should result into the vite environment', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    const rootStore = createRootStore(tokenSource, createTenantStore(tokenSource), 'tenant-1');

    // then
    expect(rootStore.inputStore).toBeInstanceOf(InputStore);
  });
});
