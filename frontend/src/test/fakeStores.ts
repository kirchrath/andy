import { vi } from 'vitest';

import type {
  AiSettingListDto,
  AiTestResultDto,
  AlertDto,
  AlertListDto,
  AppointmentDto,
  AppointmentListDto,
  AndyAlertClient,
  AndyAppointmentClient,
  AndyContractClient,
  AndyShoppingClient,
  AndyInvoiceClient,
  ContractDto,
  ShoppingItemDto,
  ShoppingItemListDto,
  ContractListDto,
  InvoiceDto,
  InvoiceListDto,
  AndyAskClient,
  AskEvent,
  AskRequestDto,
  AskStatusDto,
  AskStreamer,
  AndyCoreClient,
  AndyGraphClient,
  AndyKafkaClient,
  AndyMailClient,
  GraphDto,
  MailImportResultDto,
  MailSettingListDto,
  MailTestResultDto,
  ClusterDto,
  ClusterListDto,
  AndyNoteClient,
  AndyProjectClient,
  ProjectDto,
  ProjectListDto,
  ProjectListItemDto,
  AndyTaskClient,
  InboundEventListDto,
  NoteDto,
  NoteListDto,
  PushConnector,
  PushHandlers,
  TaskDto,
  TaskListDto,
} from '../api';
import type { Notifier, NotifierPermission } from '../services';
import { RootStore, translate } from '../stores';

const EMPTY_LIST: InboundEventListDto = { items: [], totalPages: 0, totalCount: 0 };
const EMPTY_PAGE = { items: [], totalPages: 0, totalCount: 0 };

export const TASK: TaskDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    title: 'Pay the electricity bill',
    description: 'Customer number 4711',
    dueDate: '2026-11-30T09:00:00Z',
    priority: 'HIGH',
    status: 'OPEN',
    source: 'CORE',
    sourceId: 'core-task-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-24T08:12:00Z', lastModifiedDate: '2026-11-26T13:03:00Z', version: 3 },
};

export const INVOICE: InvoiceDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    issuer: 'Power Ltd',
    invoiceNumber: 'R-4711',
    amount: 42.5,
    currency: 'EUR',
    description: 'Electricity for November',
    dueDate: '2026-11-30T09:00:00Z',
    status: 'OPEN',
    source: 'CORE',
    sourceId: 'core-invoice-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-24T08:12:00Z', lastModifiedDate: '2026-11-26T13:03:00Z', version: 3 },
};

export const CONTRACT: ContractDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    counterparty: 'Telekom',
    title: 'Mobile plan',
    description: 'Two years',
    startDate: '2026-01-01T00:00:00Z',
    endDate: '2027-12-31T00:00:00Z',
    cancellationDeadline: '2027-09-30T00:00:00Z',
    status: 'ACTIVE',
    source: 'CORE',
    sourceId: 'core-contract-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-24T08:12:00Z', lastModifiedDate: '2026-11-26T13:03:00Z', version: 3 },
};

export const SHOPPING_ITEM: ShoppingItemDto = {
  data: {
    area: 'PERSONAL',
    name: 'Milk',
    quantity: 2,
    unit: 'l',
    category: 'Dairy',
    note: 'organic',
    status: 'OPEN',
    source: 'CORE',
    sourceId: 'core-item-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-24T08:12:00Z', lastModifiedDate: '2026-11-26T13:03:00Z', version: 3 },
};

export const ALERT: AlertDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    title: 'NAS disk almost full',
    message: 'Volume 1 is 94 % full',
    severity: 'CRITICAL',
    affectedSystem: 'nas01',
    status: 'OPEN',
    source: 'CORE',
    sourceId: 'core-alert-1',
  },
  audit: { createdDate: '2026-11-26T16:05:00Z', lastModifiedDate: '2026-11-26T16:05:00Z', version: 0 },
};

export const NOTE: NoteDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    title: 'Owners meeting',
    summary: 'Roof will be renovated in May',
    status: 'ACTIVE',
    source: 'CORE',
    sourceId: 'core-note-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-26T13:02:00Z', lastModifiedDate: '2026-11-26T13:20:00Z', version: 2 },
};

function respond<T>(data: T | undefined, status = 200) {
  return Promise.resolve({ data, error: undefined, response: new Response(null, { status }) });
}

export function fakeAndyCoreClient(
  list: InboundEventListDto = EMPTY_LIST,
  aiSettings: AiSettingListDto = { items: [] },
) {
  const GET = vi.fn((path?: string): Promise<{ data: unknown; error: undefined; response: Response }> =>
    path === '/settings/ai' ? respond(aiSettings) : respond(list),
  );
  const POST = vi.fn((path?: string) =>
    path?.endsWith('/test') ? respond<AiTestResultDto>({ ok: true, message: 'OK' }) : respond({ id: 'new-id' }, 202),
  );
  const PUT = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, PUT, client: { GET, POST, PUT } as unknown as AndyCoreClient };
}

/** Answers list requests with the list and all other requests with the element (or 404 if it is null). */
function fakeElementClient<List, Element>(
  listPath: string,
  list: List,
  element: Element | null,
  tags: string[] = [],
  suggestions = 'tags',
) {
  const answer = () => (element === null ? respond<Element>(undefined, 404) : respond(element));
  const GET = vi.fn((path: string) => (path === listPath ? respond<List | Element>(list) : answer()));
  const POST = vi.fn(answer);
  const PUT = vi.fn(answer);
  return { GET, POST, PUT, client: { GET: withTags(GET, `${listPath}/${suggestions}`, tags), POST, PUT } };
}

/**
 * The tag suggestions are answered beside the mock of the lists, so that tests of the lists neither count nor consume
 * these calls.
 */
function withTags<Args extends unknown[], Answer>(
  GET: (path: string, ...rest: Args) => Promise<Answer>,
  tagsPath: string,
  tags: string[],
) {
  return (path: string, ...rest: Args) =>
    path === tagsPath ? (respond<string[]>(tags) as Promise<Answer>) : GET(path, ...rest);
}

export function fakeAndyContractClient(
  list: ContractListDto = EMPTY_PAGE,
  contract: ContractDto | null = CONTRACT,
  tags: string[] = [],
) {
  const fake = fakeElementClient<ContractListDto, ContractDto>('/contracts', list, contract, tags);
  return { ...fake, client: fake.client as unknown as AndyContractClient };
}

const EMPTY_SHOPPING: ShoppingItemListDto = { items: [], totalCount: 0 };

export function fakeAndyShoppingClient(
  list: ShoppingItemListDto = EMPTY_SHOPPING,
  item: ShoppingItemDto | null = SHOPPING_ITEM,
  categories: string[] = [],
) {
  const fake = fakeElementClient<ShoppingItemListDto, ShoppingItemDto>(
    '/shopping-items',
    list,
    item,
    categories,
    'categories',
  );
  return { ...fake, client: fake.client as unknown as AndyShoppingClient };
}

export function fakeAndyInvoiceClient(
  list: InvoiceListDto = EMPTY_PAGE,
  invoice: InvoiceDto | null = INVOICE,
  tags: string[] = [],
) {
  const fake = fakeElementClient<InvoiceListDto, InvoiceDto>('/invoices', list, invoice, tags);
  return { ...fake, client: fake.client as unknown as AndyInvoiceClient };
}

export function fakeAndyTaskClient(
  list: TaskListDto = EMPTY_PAGE,
  task: TaskDto | null = TASK,
  dueList: TaskListDto = EMPTY_PAGE,
  tags: string[] = [],
) {
  const fake = fakeElementClient<TaskListDto, TaskDto>('/tasks', list, task, tags);
  const GET = vi.fn((path: string) =>
    path === '/tasks/due' ? respond<TaskListDto | TaskDto>(dueList) : fake.GET(path),
  );
  return {
    ...fake,
    GET,
    client: { ...fake.client, GET: withTags(GET, '/tasks/tags', tags) } as unknown as AndyTaskClient,
  };
}

export function fakeAndyAlertClient(
  list: AlertListDto = EMPTY_PAGE,
  alert: AlertDto | null = ALERT,
  tags: string[] = [],
) {
  const fake = fakeElementClient<AlertListDto, AlertDto>('/alerts', list, alert, tags);
  return { ...fake, client: fake.client as unknown as AndyAlertClient };
}

export const APPOINTMENT: AppointmentDto = {
  data: {
    area: 'PERSONAL',
    tags: [],
    title: 'Dentist Dr. Weber',
    start: '2026-12-01T09:00:00Z',
    end: '2026-12-01T10:00:00Z',
    allDay: false,
    location: 'Practice at the market',
    description: 'Bring the bonus booklet',
    status: 'SCHEDULED',
    source: 'CORE',
    sourceId: 'core-appointment-1',
    edited: false,
  },
  audit: { createdDate: '2026-11-26T08:00:00Z', lastModifiedDate: '2026-11-26T08:00:00Z', version: 1 },
};

export function fakeAndyAppointmentClient(
  list: AppointmentListDto = EMPTY_PAGE,
  appointment: AppointmentDto | null = APPOINTMENT,
  tags: string[] = [],
) {
  const fake = fakeElementClient<AppointmentListDto, AppointmentDto>('/appointments', list, appointment, tags);
  const GET = vi.fn((path: string) =>
    path === '/appointments/range' ? respond<AppointmentListDto | AppointmentDto>(list) : fake.GET(path),
  );
  return {
    ...fake,
    GET,
    client: { ...fake.client, GET: withTags(GET, '/appointments/tags', tags) } as unknown as AndyAppointmentClient,
  };
}

export function fakeAndyNoteClient(list: NoteListDto = EMPTY_PAGE, note: NoteDto | null = NOTE, tags: string[] = []) {
  const fake = fakeElementClient<NoteListDto, NoteDto>('/notes', list, note, tags);
  return { ...fake, client: fake.client as unknown as AndyNoteClient };
}

export const PROJECT_ITEM: ProjectListItemDto = {
  id: 'project-1',
  name: 'Move',
  description: 'Flat in Cologne',
  status: 'ACTIVE',
  area: 'PERSONAL',
  createdDate: '2026-11-20T10:00:00Z',
};

export const PROJECT: ProjectDto = {
  data: { name: 'Move', description: 'Flat in Cologne', status: 'ACTIVE', area: 'PERSONAL' },
  audit: { createdDate: '2026-11-20T10:00:00Z', lastModifiedDate: '2026-11-21T10:00:00Z', version: 2 },
};

export function fakeAndyProjectClient(list: ProjectListDto = EMPTY_PAGE, project: ProjectDto | null = PROJECT) {
  const fake = fakeElementClient<ProjectListDto, ProjectDto>('/projects', list, project);
  return { ...fake, client: fake.client as unknown as AndyProjectClient };
}

export const CLUSTER: ClusterDto = {
  name: 'partner',
  area: 'WORK',
  bootstrapServers: 'kafka.partner.test:9092',
  topicPattern: '.*dlt$',
  enabled: true,
  status: 'OK',
  failures: 0,
  lastPolledDate: '2026-11-29T10:00:00Z',
};

/** Answers the list and, on a switch, the cluster of the path with the new state (or 404 for an unknown one). */
export function fakeAndyKafkaClient(list: ClusterListDto = { items: [] }) {
  const GET = vi.fn(() => respond(list));
  const PUT = vi.fn((_path: string, init: { params: { path: { name: string } }; body: { enabled: boolean } }) => {
    const cluster = list.items.find(({ name }) => name === init.params.path.name);
    return cluster === undefined
      ? respond<ClusterDto>(undefined, 404)
      : respond({ ...cluster, enabled: init.body.enabled });
  });
  return { GET, PUT, client: { GET, PUT } as unknown as AndyKafkaClient };
}

/** The settings endpoints of andy-core (AI) and andy-mail: every call answers 200/204 with the given bodies. */
export function fakeAndyMailClient(mail: MailSettingListDto = { accounts: [], directories: [] }) {
  const GET = vi.fn(() => respond(mail));
  const PUT = vi.fn(() => respond<undefined>(undefined, 204));
  const POST = vi.fn((path?: string) =>
    path === '/emails/files'
      ? respond<MailImportResultDto>({ imported: 1, alreadyKnown: 0, failed: [] })
      : respond<MailTestResultDto>({ ok: true, message: '' }),
  );
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, PUT, POST, DELETE, client: { GET, PUT, POST, DELETE } as unknown as AndyMailClient };
}

export const GRAPH: GraphDto = {
  nodes: [
    { id: 'task-1', kind: 'TASK', area: 'PERSONAL', label: 'Pay the electricity bill', status: 'OPEN', active: true },
    { id: 'note-1', kind: 'NOTE', area: 'PERSONAL', label: 'Owners meeting', status: 'ACTIVE', active: true },
    { id: 'appointment-1', kind: 'APPOINTMENT', area: 'PERSONAL', label: 'Dentist', status: 'SCHEDULED', active: true },
    { id: 'alert-1', kind: 'ALERT', area: 'PERSONAL', label: 'Disk almost full', status: 'OPEN', active: true },
    { id: 'invoice-1', kind: 'INVOICE', area: 'PERSONAL', label: 'Power Ltd', status: 'OPEN', active: true },
    { id: 'contract-1', kind: 'CONTRACT', area: 'PERSONAL', label: 'Mobile plan', status: 'ACTIVE', active: true },
    {
      id: 'shopping-item-1',
      kind: 'SHOPPING_ITEM',
      area: 'PERSONAL',
      label: 'Milk',
      status: 'OPEN',
      active: true,
    },
    { id: 'project-1', kind: 'PROJECT', area: 'PERSONAL', label: 'Move', status: 'ACTIVE', active: true },
    { id: 'tag-1', kind: 'TAG', area: 'PERSONAL', label: 'home', active: true },
    { id: 'day-1', kind: 'DAY', area: 'PERSONAL', label: '2026-12-01', active: true, date: '2026-12-01' },
  ],
  edges: [
    { source: 'task-1', target: 'project-1', kind: 'IN_PROJECT' },
    { source: 'task-1', target: 'tag-1', kind: 'HAS_TAG' },
    { source: 'appointment-1', target: 'day-1', kind: 'ON_DAY' },
  ],
  truncated: false,
  matchingElements: 8,
  shownElements: 8,
};

/** Answers the graph; a result of the shown filters can be given. */
export function fakeAndyGraphClient(graph: GraphDto = GRAPH) {
  const GET = vi.fn(() => respond(graph));
  return { GET, client: { GET } as unknown as AndyGraphClient };
}

/** Answers whether the areas have an AI provider. */
export function fakeAndyAskClient(status: AskStatusDto = { configured: true }) {
  const GET = vi.fn(() => respond(status));
  return { GET, client: { GET } as unknown as AndyAskClient };
}

/** Answers every question with the given events; the requests can be checked. */
export function fakeAskStreamer(events: AskEvent[] = [{ type: 'done', toolCallsLimited: false }]) {
  const requests: AskRequestDto[] = [];
  const streamer = vi.fn<AskStreamer>(async function* (request) {
    await Promise.resolve();
    requests.push(request);
    yield* events;
  });
  return { streamer, requests };
}

/** A notifier that is supported, allowed to ask and shows nothing; the calls can be checked. */
export function fakeNotifier(permission: NotifierPermission = 'default', answer: NotifierPermission = 'granted') {
  let current = permission;
  const request = vi.fn(() => {
    current = answer;
    return Promise.resolve(answer);
  });
  const show = vi.fn();
  const notifier: Notifier = { permission: () => current, request, show };
  return { notifier, request, show };
}

export function fakePushConnector<Signal = { id: string }>() {
  const handlers: PushHandlers<Signal>[] = [];
  const close = vi.fn(() => Promise.resolve());
  const connect = vi.fn<PushConnector<Signal>>((pushHandlers) => {
    handlers.push(pushHandlers);
    return { close };
  });
  return { connect, close, handlers };
}

interface FakeRootStoreOptions {
  taskList?: TaskListDto;
  /** The tasks that are due in the range of the calendar (Termine). */
  dueTaskList?: TaskListDto;
  task?: TaskDto | null;
  alertList?: AlertListDto;
  alert?: AlertDto | null;
  noteList?: NoteListDto;
  note?: NoteDto | null;
  appointmentList?: AppointmentListDto;
  appointment?: AppointmentDto | null;
  projectList?: ProjectListDto;
  project?: ProjectDto | null;
  clusterList?: ClusterListDto;
  graph?: GraphDto;
  aiSettings?: AiSettingListDto;
  mailSettings?: MailSettingListDto;
  /** Whether the areas have an AI provider (default: yes), and the events Andy answers every question with. */
  askStatus?: AskStatusDto;
  askEvents?: AskEvent[];
  /** The tags in use, as the services list them for the filter and the suggestions. */
  taskTags?: string[];
  noteTags?: string[];
  appointmentTags?: string[];
  alertTags?: string[];
  invoiceList?: InvoiceListDto;
  invoice?: InvoiceDto | null;
  invoiceTags?: string[];
  contractList?: ContractListDto;
  contract?: ContractDto | null;
  contractTags?: string[];
  shoppingList?: ShoppingItemListDto;
  shoppingItem?: ShoppingItemDto | null;
  shoppingCategories?: string[];
  /** What the browser says about notifications at the start, and what the user answers when asked. */
  notifierPermission?: NotifierPermission;
  notifierAnswer?: NotifierPermission;
}

export function fakeRootStore(
  list?: InboundEventListDto,
  {
    taskList,
    dueTaskList,
    task,
    alertList,
    alert,
    noteList,
    note,
    appointmentList,
    appointment,
    projectList,
    project,
    clusterList,
    graph,
    aiSettings,
    mailSettings,
    askStatus,
    askEvents,
    taskTags,
    noteTags,
    appointmentTags,
    alertTags,
    invoiceList,
    invoice,
    invoiceTags,
    contractList,
    contract,
    contractTags,
    shoppingList,
    shoppingItem,
    shoppingCategories,
    notifierPermission,
    notifierAnswer,
  }: FakeRootStoreOptions = {},
) {
  const andyCore = fakeAndyCoreClient(list, aiSettings);
  const push = fakePushConnector();
  const andyTask = fakeAndyTaskClient(taskList, task, dueTaskList, taskTags);
  const taskPush = fakePushConnector();
  const andyAlert = fakeAndyAlertClient(alertList, alert, alertTags);
  const alertPush = fakePushConnector();
  const andyNote = fakeAndyNoteClient(noteList, note, noteTags);
  const notePush = fakePushConnector();
  const andyAppointment = fakeAndyAppointmentClient(appointmentList, appointment, appointmentTags);
  const appointmentPush = fakePushConnector();
  const andyProject = fakeAndyProjectClient(projectList, project);
  const projectPush = fakePushConnector();
  const andyKafka = fakeAndyKafkaClient(clusterList);
  const andyGraph = fakeAndyGraphClient(graph);
  const andyMail = fakeAndyMailClient(mailSettings);
  const andyAsk = fakeAndyAskClient(askStatus);
  const andyInvoice = fakeAndyInvoiceClient(invoiceList, invoice, invoiceTags);
  const invoicePush = fakePushConnector();
  const andyContract = fakeAndyContractClient(contractList, contract, contractTags);
  const contractPush = fakePushConnector();
  const andyShopping = fakeAndyShoppingClient(shoppingList, shoppingItem, shoppingCategories);
  const shoppingPush = fakePushConnector();
  const ask = fakeAskStreamer(askEvents);
  const notifier = fakeNotifier(notifierPermission, notifierAnswer);
  return {
    rootStore: new RootStore({
      andyCoreClient: andyCore.client,
      connectAndyCorePush: push.connect,
      andyTaskClient: andyTask.client,
      connectAndyTaskPush: taskPush.connect,
      andyAlertClient: andyAlert.client,
      connectAndyAlertPush: alertPush.connect,
      andyNoteClient: andyNote.client,
      connectAndyNotePush: notePush.connect,
      andyAppointmentClient: andyAppointment.client,
      connectAndyAppointmentPush: appointmentPush.connect,
      andyProjectClient: andyProject.client,
      connectAndyProjectPush: projectPush.connect,
      andyKafkaClient: andyKafka.client,
      andyGraphClient: andyGraph.client,
      andyMailClient: andyMail.client,
      andyAskClient: andyAsk.client,
      andyInvoiceClient: andyInvoice.client,
      connectAndyInvoicePush: invoicePush.connect,
      andyContractClient: andyContract.client,
      connectAndyContractPush: contractPush.connect,
      andyShoppingClient: andyShopping.client,
      connectAndyShoppingPush: shoppingPush.connect,
      askStreamer: ask.streamer,
      notifier: notifier.notifier,
      translate,
    }),
    andyCore,
    push,
    andyTask,
    taskPush,
    andyAlert,
    alertPush,
    andyNote,
    notePush,
    andyAppointment,
    appointmentPush,
    andyProject,
    projectPush,
    andyKafka,
    andyGraph,
    andyMail,
    andyAsk,
    ask,
    andyInvoice,
    invoicePush,
    andyContract,
    contractPush,
    andyShopping,
    shoppingPush,
    notifier,
  };
}
