import { vi } from 'vitest';

import type {
  AndyLocalClient,
  AiSettingDto,
  AskConversationDto,
  AskMessageDto,
  AskSourceDto,
  OAuthApplicationDto,
  AiTestResultDto,
  NotificationDto,
  NotificationListDto,
  SourceDto,
  SourceListDto,
  SourceTestResultDto,
  TargetDto,
  TargetListDto,
  TargetTestResultDto,
  ElementTypeSettingDto,
  AndyClient,
  AndyTenantClient,
  ContractDto,
  ContractListDto,
  InvoiceDto,
  InvoiceListDto,
  ChangedDto,
  AppointmentDto,
  AppointmentListDto,
  DocumentDto,
  DocumentListDto,
  GraphDto,
  InputListDto,
  NoteDto,
  NoteListDto,
  ProjectDto,
  ProjectListDto,
  ProjectListItemDto,
  ShoppingItemDto,
  ShoppingItemListDto,
  PushConnector,
  PushHandlers,
  TaskDto,
  TaskListDto,
  TenantListItemDto,
} from '../api';
import type { BrowserPushSubscription, Notifier, NotifierPermission, WebPushBrowser } from '../services';
import { RootStore, TenantStore, translate } from '../stores';

const EMPTY_LIST: InputListDto = { items: [], totalPages: 0, totalCount: 0 };
const EMPTY_PAGE = { items: [], totalPages: 0, totalCount: 0 };

export const TASK: TaskDto = {
  data: {
    tags: [],
    title: 'Pay the electricity bill',
    description: 'Customer number 4711',
    dueDate: '2026-11-30T09:00:00Z',
    priority: 'HIGH',
    status: 'OPEN',
    source: 'MANUAL',
    edited: false,
  },
  audit: {
    createdBy: 'anna',
    lastModifiedBy: 'anna',
    createdDate: '2026-11-24T08:12:00Z',
    lastModifiedDate: '2026-11-26T13:03:00Z',
    version: 3,
  },
};

export const TENANTS: TenantListItemDto[] = [
  { id: 'tenant-1', name: 'Family', role: 'OWNER' },
  { id: 'tenant-2', name: 'Work', role: 'MEMBER' },
];

/** Answers the list of the tenants; `null` answers with an error. */
export function fakeAndyClient(tenants: TenantListItemDto[] | null = TENANTS) {
  const GET = vi.fn(() => respond(tenants ?? undefined, tenants === null ? 500 : 200));
  return { GET, client: { GET } as unknown as AndyClient };
}

/** Answers the management of the tenants of the local edition (everything works, the list is not changed). */
export function fakeAndyLocalClient() {
  const POST = vi.fn(() => respond(undefined, 201));
  const PUT = vi.fn(() => respond(undefined));
  const DELETE = vi.fn(() => respond(undefined, 204));
  return { POST, PUT, DELETE, client: { POST, PUT, DELETE } as unknown as AndyLocalClient };
}

export const NOTE: NoteDto = {
  data: {
    tags: [],
    title: 'Owners meeting',
    summary: 'Roof will be renovated in May',
    status: 'ACTIVE',
    source: 'MANUAL',
    edited: false,
  },
  audit: {
    createdBy: 'anna',
    lastModifiedBy: 'anna',
    createdDate: '2026-11-26T13:02:00Z',
    lastModifiedDate: '2026-11-26T13:20:00Z',
    version: 2,
  },
};

function respond<T>(data: T | undefined, status = 200) {
  return Promise.resolve({ data, error: undefined, response: new Response(null, { status }) });
}

/** Answers the list of the inputs; a new input and a retry are accepted. */
export function fakeAndyInputClient(list: InputListDto = EMPTY_LIST) {
  const GET = vi.fn(() => respond(list));
  const POST = vi.fn(() => respond({ id: 'new-id' }, 202));
  return { GET, POST, client: { GET, POST } as unknown as AndyTenantClient };
}

/** Answers list requests with the list and all other requests with the element (or 404 if it is null). */
function fakeElementClient<List, Element>(listPath: string, list: List, element: Element | null, tags: string[] = []) {
  const answer = () => (element === null ? respond<Element>(undefined, 404) : respond(element));
  const GET = vi.fn((path: string) => (path === listPath ? respond<List | Element>(list) : answer()));
  const POST = vi.fn(answer);
  const PUT = vi.fn(answer);
  return { GET, POST, PUT, client: { GET: withTags(GET, `${listPath}/tags`, tags), POST, PUT } };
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
    client: { ...fake.client, GET: withTags(GET, '/tasks/tags', tags) } as unknown as AndyTenantClient,
  };
}

export const APPOINTMENT: AppointmentDto = {
  data: {
    tags: [],
    title: 'Dentist Dr. Weber',
    start: '2026-12-01T09:00:00Z',
    end: '2026-12-01T10:00:00Z',
    allDay: false,
    location: 'Practice at the market',
    description: 'Bring the bonus booklet',
    status: 'SCHEDULED',
    source: 'MANUAL',
    edited: false,
  },
  audit: {
    createdBy: 'anna',
    lastModifiedBy: 'anna',
    createdDate: '2026-11-26T08:00:00Z',
    lastModifiedDate: '2026-11-26T08:00:00Z',
    version: 1,
  },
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
    client: { ...fake.client, GET: withTags(GET, '/appointments/tags', tags) } as unknown as AndyTenantClient,
  };
}

export function fakeAndyNoteClient(list: NoteListDto = EMPTY_PAGE, note: NoteDto | null = NOTE, tags: string[] = []) {
  const fake = fakeElementClient<NoteListDto, NoteDto>('/notes', list, note, tags);
  return { ...fake, client: fake.client as unknown as AndyTenantClient };
}

export const SHOPPING_ITEM: ShoppingItemDto = {
  id: 'milk',
  data: { text: 'Milk', quantity: 2, checked: false, deleted: false },
  audit: {
    createdBy: 'anna',
    lastModifiedBy: 'anna',
    createdDate: '2026-11-26T08:00:00Z',
    lastModifiedDate: '2026-11-26T08:00:00Z',
    version: 1,
  },
};

export const SHOPPING_ITEM_CHECKED: ShoppingItemDto = {
  id: 'bread',
  data: { text: 'Bread', quantity: 1, checked: true, checkedDate: '2026-11-26T09:00:00Z', deleted: false },
  audit: { ...SHOPPING_ITEM.audit, version: 2 },
};

/** Answers the list; every other call is accepted. */
export function fakeAndyShoppingClient(list: ShoppingItemListDto = { items: [] }) {
  const GET = vi.fn(() => respond(list));
  const POST = vi.fn(() => respond<undefined>(undefined, 200));
  const PUT = vi.fn(() => respond<undefined>(undefined, 200));
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, PUT, DELETE, client: { GET, POST, PUT, DELETE } as unknown as AndyTenantClient };
}

export const DOCUMENT: DocumentDto = {
  id: 'doc-1',
  ownerType: 'CONTRACT',
  ownerId: 'contract-1',
  fileName: 'contract.pdf',
  contentType: 'application/pdf',
  size: 2048,
  audit: SHOPPING_ITEM.audit,
};

/** Answers the list and the content; uploads and deletions are accepted. */
export function fakeAndyDocumentClient(list: DocumentListDto = { items: [] }) {
  const GET = vi.fn((path: string) =>
    path === '/documents/{id}/content' ? respond<Blob>(new Blob(['content'])) : respond<DocumentListDto>(list),
  );
  const POST = vi.fn(() => respond<DocumentDto>(DOCUMENT, 201));
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, DELETE, client: { GET, POST, DELETE } as unknown as AndyTenantClient };
}

export const AI_SETTING: AiSettingDto = {
  type: 'OLLAMA',
  baseUrl: 'https://ollama.example.org',
  model: 'llama3',
  apiKeySet: true,
  ollamaAllowed: false,
  askMaxToolCalls: 6,
  askMaxResults: 20,
  audit: SHOPPING_ITEM.audit,
};

export const OAUTH_APPLICATION: OAuthApplicationDto = {
  provider: 'GOOGLE',
  clientId: 'google-client',
  clientSecretSet: true,
  audit: SHOPPING_ITEM.audit,
};

export const ELEMENT_TYPES: ElementTypeSettingDto[] = [
  { type: 'TASK', active: true },
  { type: 'NOTE', active: false },
];

/** Answers the AI setting (or 404 if it is null), its test and the element types; changes are accepted. */
export function fakeAndySettingsClient(
  ai: AiSettingDto | null = AI_SETTING,
  elementTypes: ElementTypeSettingDto[] = ELEMENT_TYPES,
  oauthApplications: OAuthApplicationDto[] = [OAUTH_APPLICATION],
) {
  const GET = vi.fn((path: string) =>
    path === '/settings/element-types'
      ? respond<{ items: ElementTypeSettingDto[] }>({ items: elementTypes })
      : path === '/settings/oauth'
        ? respond<{ items: OAuthApplicationDto[] }>({ items: oauthApplications })
        : respond<AiSettingDto>(ai ?? undefined, ai === null ? 404 : 200),
  );
  const PUT = vi.fn((path: string, request: { body: { active?: boolean }; params?: { path: { type: string } } }) =>
    path === '/settings/element-types/{type}'
      ? respond<ElementTypeSettingDto>({
          type: request.params?.path.type as ElementTypeSettingDto['type'],
          active: Boolean(request.body.active),
        })
      : path === '/settings/oauth/{provider}'
        ? respond<OAuthApplicationDto>(OAUTH_APPLICATION)
        : respond<AiSettingDto>(AI_SETTING),
  );
  const POST = vi.fn(() => respond<AiTestResultDto>({ ok: true, message: 'Hello' }));
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, PUT, POST, DELETE, client: { GET, PUT, POST, DELETE } as unknown as AndyTenantClient };
}

export const SOURCE: SourceDto = {
  id: 'source-1',
  type: 'MAIL_IMAP',
  name: 'Private mail',
  host: 'imap.example.org',
  port: 993,
  username: 'anna',
  passwordSet: true,
  mailbox: 'INBOX',
  since: '2026-01-01',
  excludedSenders: ['news@shop.de'],
  excludedSubjects: [],
  excludedTexts: [],
  skippedMails: 3,
  audit: SHOPPING_ITEM.audit,
};

/** Answers the list of the sources and accepts changes, tests and the connection to a provider. */
export function fakeAndySourceClient(list: SourceListDto = { items: [SOURCE] }) {
  const GET = vi.fn(() => respond<SourceListDto>(list));
  const POST = vi.fn((path: string) =>
    path === '/sources/{id}/test'
      ? respond<SourceTestResultDto>({ success: true, message: 'Connected' })
      : path === '/sources/{id}/connect'
        ? respond<{ url: string }>({ url: 'https://accounts.example.org/consent' })
        : respond<{ id: string }>({ id: 'source-2' }, 201),
  );
  const PUT = vi.fn(() => respond<SourceDto>(SOURCE));
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, PUT, DELETE, client: { GET, POST, PUT, DELETE } as unknown as AndyTenantClient };
}

export const NOTIFICATION: NotificationDto = {
  id: 'notification-1',
  kind: 'SOURCE_RECONNECT',
  subjectId: 'source-1',
  text: 'Private mail',
  createdDate: '2026-11-26T13:20:00Z',
};

export const ASK_SOURCE: AskSourceDto = { id: 'task-1', kind: 'TASK', title: 'Pay the electricity bill' };

export const ASK_CONVERSATION: AskConversationDto = {
  id: 'conversation-1',
  title: 'What is open?',
  createdDate: '2026-11-24T08:12:00Z',
  lastModifiedDate: '2026-11-24T08:13:00Z',
};

export const ASK_MESSAGES: AskMessageDto[] = [
  { id: 'message-1', role: 'MEMBER', content: 'What is open?', sources: [], createdDate: '2026-11-24T08:12:00Z' },
  {
    id: 'message-2',
    role: 'ASSISTANT',
    content: 'The electricity bill is open.',
    sources: [ASK_SOURCE],
    createdDate: '2026-11-24T08:13:00Z',
  },
];

/** The body of an answer: server-sent events as the service sends them. */
export function eventStream(...events: [string, unknown][]): ReadableStream<Uint8Array> {
  const encoder = new TextEncoder();
  return new ReadableStream({
    start(controller) {
      for (const [event, data] of events) {
        controller.enqueue(encoder.encode(`event:${event}\ndata:${JSON.stringify(data)}\n\n`));
      }
      controller.close();
    },
  });
}

/** Answers the conversations; a question is answered with the two parts "Pack " and "boxes". */
export function fakeAndyAskClient(
  conversations: AskConversationDto[] = [ASK_CONVERSATION],
  messages: AskMessageDto[] = ASK_MESSAGES,
) {
  const GET = vi.fn((path: string) =>
    path === '/conversations'
      ? respond<AskConversationDto[]>(conversations)
      : respond({ id: ASK_CONVERSATION.id, title: ASK_CONVERSATION.title, messages }),
  );
  const POST = vi.fn((path: string): Promise<unknown> =>
    path === '/conversations'
      ? respond<AskConversationDto>({ ...ASK_CONVERSATION, id: 'conversation-new', title: '' }, 201)
      : respond(eventStream(['token', { text: 'Pack ' }], ['token', { text: 'boxes' }], ['done', ASK_MESSAGES[1]])),
  );
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, DELETE, client: { GET, POST, DELETE } as unknown as AndyTenantClient };
}

export function fakeAndyNotificationClient(list: NotificationListDto = { items: [] }) {
  const GET = vi.fn(() => respond<NotificationListDto>(list));
  return { GET, client: { GET } as unknown as AndyTenantClient };
}

export const TARGET: TargetDto = {
  id: 'target-1',
  type: 'CALDAV',
  kind: 'TASK',
  name: 'Home calendar',
  url: 'https://cal.example.org/anna',
  username: 'anna',
  passwordSet: true,
  paused: false,
  audit: SHOPPING_ITEM.audit,
};

/** Answers the list of the targets and accepts changes, tests and the connection to a provider. */
export function fakeAndyTargetClient(list: TargetListDto = { items: [TARGET] }) {
  const GET = vi.fn(() => respond<TargetListDto>(list));
  const POST = vi.fn((path: string) =>
    path === '/targets/{id}/test'
      ? respond<TargetTestResultDto>({ success: true, message: 'Connected' })
      : path === '/targets/{id}/connect'
        ? respond<{ url: string }>({ url: 'https://accounts.example.org/consent' })
        : respond<{ id: string }>({ id: 'target-2' }, 201),
  );
  const PUT = vi.fn(() => respond<TargetDto>(TARGET));
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { GET, POST, PUT, DELETE, client: { GET, POST, PUT, DELETE } as unknown as AndyTenantClient };
}

export const CONTRACT: ContractDto = {
  id: 'contract-1',
  data: {
    provider: 'Power company',
    title: 'Electricity',
    contractNumber: 'C-4711',
    startDate: '2025-01-01',
    durationMonths: 12,
    noticeAmount: 3,
    noticeUnit: 'MONTHS',
    costAmount: 59.9,
    costCurrency: 'EUR',
    costInterval: 'MONTHLY',
    nextCancellationDate: '2026-09-30',
    cancellationDateSetByMember: false,
    leadWeeks: 4,
    status: 'ACTIVE',
    edited: false,
    deleted: false,
  },
  audit: { ...SHOPPING_ITEM.audit, version: 3 },
};

export const INVOICE: InvoiceDto = {
  id: 'invoice-1',
  data: {
    sender: 'Power company',
    invoiceNumber: 'R-2026-11',
    amount: 59.9,
    currency: 'EUR',
    invoiceDate: '2026-11-01',
    dueDate: '2026-11-30',
    contractId: 'contract-1',
    status: 'OPEN',
    edited: false,
    deleted: false,
  },
  audit: { ...SHOPPING_ITEM.audit, version: 2 },
};

/** Answers the list and the contract for every id (or 404 if it is null); changes answer with the contract. */
export function fakeAndyContractClient(list: ContractListDto = { items: [] }, contract: ContractDto | null = CONTRACT) {
  const fake = fakeElementClient<ContractListDto, ContractDto>('/contracts', list, contract);
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { ...fake, DELETE, client: { ...fake.client, DELETE } as unknown as AndyTenantClient };
}

export function fakeAndyInvoiceClient(list: InvoiceListDto = { items: [] }, invoice: InvoiceDto | null = INVOICE) {
  const fake = fakeElementClient<InvoiceListDto, InvoiceDto>('/invoices', list, invoice);
  const DELETE = vi.fn(() => respond<undefined>(undefined, 204));
  return { ...fake, DELETE, client: { ...fake.client, DELETE } as unknown as AndyTenantClient };
}

export const PROJECT_ITEM: ProjectListItemDto = {
  id: 'project-1',
  name: 'Move',
  description: 'Flat in Cologne',
  status: 'ACTIVE',
};

export const PROJECT: ProjectDto = {
  data: { name: 'Move', description: 'Flat in Cologne', status: 'ACTIVE' },
  audit: {
    createdBy: 'anna',
    lastModifiedBy: 'anna',
    createdDate: '2026-11-20T10:00:00Z',
    lastModifiedDate: '2026-11-21T10:00:00Z',
    version: 2,
  },
};

export function fakeAndyProjectClient(list: ProjectListDto = EMPTY_PAGE, project: ProjectDto | null = PROJECT) {
  const fake = fakeElementClient<ProjectListDto, ProjectDto>('/projects', list, project);
  return { ...fake, client: fake.client as unknown as AndyTenantClient };
}

export const GRAPH: GraphDto = {
  nodes: [
    { id: 'task-1', kind: 'TASK', label: 'Pay the electricity bill', status: 'OPEN', active: true },
    { id: 'note-1', kind: 'NOTE', label: 'Owners meeting', status: 'ACTIVE', active: true },
    { id: 'appointment-1', kind: 'APPOINTMENT', label: 'Dentist', status: 'SCHEDULED', active: true },
    { id: 'contract-1', kind: 'CONTRACT', label: 'Electricity', status: 'ACTIVE', active: true },
    { id: 'invoice-1', kind: 'INVOICE', label: 'R-2026-11', status: 'OPEN', active: true },
    { id: 'project-1', kind: 'PROJECT', label: 'Move', status: 'ACTIVE', active: true },
    { id: 'tag-1', kind: 'TAG', label: 'home', active: true },
    { id: 'day-1', kind: 'DAY', label: '2026-12-01', active: true, date: '2026-12-01' },
  ],
  edges: [
    { source: 'task-1', target: 'project-1', kind: 'IN_PROJECT' },
    { source: 'task-1', target: 'tag-1', kind: 'HAS_TAG' },
    { source: 'appointment-1', target: 'day-1', kind: 'ON_DAY' },
  ],
  truncated: false,
  matchingElements: 5,
  shownElements: 5,
};

/** Answers the graph; a result of the shown filters can be given. */
export function fakeAndyGraphClient(graph: GraphDto = GRAPH) {
  const GET = vi.fn(() => respond(graph));
  return { GET, client: { GET } as unknown as AndyTenantClient };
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

export const PUSH_SUBSCRIPTION: BrowserPushSubscription = {
  endpoint: 'https://push.example/1',
  p256dh: 'p',
  auth: 'a',
};

/** Web Push of a browser that can do it; `subscribed` says whether it is subscribed at the start. */
export function fakeWebPushBrowser(subscribed = false, supported = true) {
  let current: BrowserPushSubscription | null = subscribed ? PUSH_SUBSCRIPTION : null;
  const subscribe = vi.fn(() => {
    current = PUSH_SUBSCRIPTION;
    return Promise.resolve(PUSH_SUBSCRIPTION);
  });
  const unsubscribe = vi.fn(() => {
    const endpoint = current?.endpoint ?? null;
    current = null;
    return Promise.resolve(endpoint);
  });
  const browser: WebPushBrowser = {
    supported: () => supported,
    current: () => Promise.resolve(current),
    subscribe,
    unsubscribe,
  };
  return { browser, subscribe, unsubscribe };
}

/** Answers the key and the subscriptions of Web Push; without a key the service has none (the local edition). */
export function fakeAndyWebPushClient(publicKey: string | null = 'public-key') {
  const GET = vi.fn(() => (publicKey === null ? respond(undefined, 404) : respond({ publicKey })));
  const PUT = vi.fn(() => respond(undefined, 204));
  const DELETE = vi.fn(() => respond(undefined, 204));
  return { GET, PUT, DELETE, client: { GET, PUT, DELETE } as unknown as AndyTenantClient };
}

export function fakePushConnector<Signal = ChangedDto>() {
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
  noteList?: NoteListDto;
  note?: NoteDto | null;
  appointmentList?: AppointmentListDto;
  appointment?: AppointmentDto | null;
  projectList?: ProjectListDto;
  project?: ProjectDto | null;
  graph?: GraphDto;
  shoppingList?: ShoppingItemListDto;
  contractList?: ContractListDto;
  contract?: ContractDto | null;
  invoiceList?: InvoiceListDto;
  invoice?: InvoiceDto | null;
  documentList?: DocumentListDto;
  ai?: AiSettingDto | null;
  sourceList?: SourceListDto;
  targetList?: TargetListDto;
  notificationList?: NotificationListDto;
  elementTypes?: ElementTypeSettingDto[];
  /** The tags in use, as the service lists them for the filter and the suggestions. */
  taskTags?: string[];
  noteTags?: string[];
  appointmentTags?: string[];
  /** What the browser says about notifications at the start, and what the user answers when asked. */
  notifierPermission?: NotifierPermission;
  notifierAnswer?: NotifierPermission;
  /** Web Push: the key of the service (`null` = none), whether the browser can do it and is subscribed at the start. */
  webPushKey?: string | null;
  webPushSupported?: boolean;
  webPushSubscribed?: boolean;
  /** The local edition: the store of the tenants manages them through the fake local client (`andyLocal`). */
  localTenants?: boolean;
}

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE';
type Part = Partial<Record<Method, (path: string, ...rest: unknown[]) => unknown>>;

/** One client of the tenant that hands every request to the fake of the module its path belongs to. */
export function combineClients(parts: Record<string, { client: unknown }>): AndyTenantClient {
  const route =
    (method: Method) =>
    (path: string, ...rest: unknown[]) => {
      const prefix = Object.keys(parts).find((key) => path === key || path.startsWith(`${key}/`));
      const handler = prefix === undefined ? undefined : (parts[prefix]?.client as Part | undefined)?.[method];
      if (handler === undefined) {
        throw new Error(`No fake for ${method} ${path}`);
      }
      return handler(path, ...rest);
    };
  return {
    GET: route('GET'),
    POST: route('POST'),
    PUT: route('PUT'),
    DELETE: route('DELETE'),
  } as unknown as AndyTenantClient;
}

export function fakeRootStore(
  list?: InputListDto,
  {
    taskList,
    dueTaskList,
    task,
    noteList,
    note,
    appointmentList,
    appointment,
    projectList,
    project,
    graph,
    shoppingList,
    contractList,
    contract,
    invoiceList,
    invoice,
    documentList,
    ai,
    elementTypes,
    sourceList,
    targetList,
    notificationList,
    taskTags,
    noteTags,
    appointmentTags,
    notifierPermission,
    notifierAnswer,
    webPushKey,
    webPushSupported,
    webPushSubscribed,
    localTenants = false,
  }: FakeRootStoreOptions = {},
) {
  const andy = fakeAndyClient();
  const andyLocal = fakeAndyLocalClient();
  const andyInput = fakeAndyInputClient(list);
  const inputPush = fakePushConnector();
  const andyTask = fakeAndyTaskClient(taskList, task, dueTaskList, taskTags);
  const taskPush = fakePushConnector();
  const andyNote = fakeAndyNoteClient(noteList, note, noteTags);
  const notePush = fakePushConnector();
  const andyAppointment = fakeAndyAppointmentClient(appointmentList, appointment, appointmentTags);
  const appointmentPush = fakePushConnector();
  const andyProject = fakeAndyProjectClient(projectList, project);
  const projectPush = fakePushConnector();
  const andyGraph = fakeAndyGraphClient(graph);
  const andyShopping = fakeAndyShoppingClient(shoppingList);
  const shoppingPush = fakePushConnector();
  const andyContract = fakeAndyContractClient(contractList, contract);
  const contractPush = fakePushConnector();
  const andyInvoice = fakeAndyInvoiceClient(invoiceList, invoice);
  const invoicePush = fakePushConnector();
  const andyNotification = fakeAndyNotificationClient(notificationList);
  const notificationPush = fakePushConnector();
  const andyDocument = fakeAndyDocumentClient(documentList);
  const andyAsk = fakeAndyAskClient();
  const andySettings = fakeAndySettingsClient(ai, elementTypes);
  const andySource = fakeAndySourceClient(sourceList);
  const andyTarget = fakeAndyTargetClient(targetList);
  const notifier = fakeNotifier(notifierPermission, notifierAnswer);
  const andyWebPush = fakeAndyWebPushClient(webPushKey);
  const webPush = fakeWebPushBrowser(webPushSubscribed, webPushSupported);
  const client = combineClients({
    '/inputs': andyInput,
    '/tasks': andyTask,
    '/notes': andyNote,
    '/appointments': andyAppointment,
    '/projects': andyProject,
    '/graph': andyGraph,
    '/shopping-items': andyShopping,
    '/contracts': andyContract,
    '/invoices': andyInvoice,
    '/documents': andyDocument,
    '/settings': andySettings,
    '/sources': andySource,
    '/targets': andyTarget,
    '/notifications': andyNotification,
    '/conversations': andyAsk,
    '/web-push': andyWebPush,
  });
  return {
    rootStore: new RootStore({
      tenantStore: new TenantStore(andy.client, localTenants ? andyLocal.client : undefined),
      tenantId: 'tenant-1',
      andyClient: client,
      connectTaskPush: taskPush.connect,
      connectNotePush: notePush.connect,
      connectAppointmentPush: appointmentPush.connect,
      connectProjectPush: projectPush.connect,
      connectInputPush: inputPush.connect,
      connectShoppingPush: shoppingPush.connect,
      connectContractPush: contractPush.connect,
      connectInvoicePush: invoicePush.connect,
      connectNotificationPush: notificationPush.connect,
      notifier: notifier.notifier,
      webPush: webPush.browser,
      translate,
    }),
    andy,
    andyLocal,
    andyInput,
    inputPush,
    andyTask,
    taskPush,
    andyNote,
    notePush,
    andyAppointment,
    appointmentPush,
    andyProject,
    projectPush,
    andyGraph,
    andyShopping,
    shoppingPush,
    andyContract,
    contractPush,
    andyInvoice,
    invoicePush,
    andyDocument,
    andySettings,
    andyAsk,
    andyWebPush,
    webPush,
    andySource,
    andyTarget,
    andyNotification,
    notificationPush,
    notifier,
  };
}
