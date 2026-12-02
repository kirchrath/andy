import {
  Activity,
  Calendar,
  FolderKanban,
  MessageCircleQuestion,
  Network,
  RadioTower,
  Settings,
  ShoppingCart,
  SquareCheck,
  SquarePen,
  StickyNote,
  TriangleAlert,
  Wallet,
  type LucideIcon,
} from 'lucide-react';

export const PATHS = {
  quickInput: '/',
  ask: '/ask',
  projects: '/projects',
  tasks: '/tasks',
  notes: '/notes',
  calendar: '/calendar',
  shopping: '/shopping',
  finance: '/finance',
  monitoring: '/monitoring',
  alerts: '/alerts',
  kafka: '/kafka',
  graph: '/graph',
  settings: '/settings',
} as const;

export type Area = Exclude<keyof typeof PATHS, 'quickInput'>;

export interface AreaDefinition {
  area: Area;
  icon: LucideIcon;
  /** Areas that do not exist yet are marked as "soon" and lead to a placeholder. */
  available: boolean;
}

/** Detail pages of the elements: `<area>/:id`. */
export const ID_PARAMETER = 'id';
export const PROJECT_PATH = `${PATHS.projects}/:${ID_PARAMETER}`;
export const NEW_PROJECT_PATH = `${PATHS.projects}/new`;
export const TASK_PATH = `${PATHS.tasks}/:${ID_PARAMETER}`;
export const NOTE_PATH = `${PATHS.notes}/:${ID_PARAMETER}`;
export const CONTRACTS_PATH = `${PATHS.finance}/contracts`;
export const CONTRACT_PATH = `${CONTRACTS_PATH}/:${ID_PARAMETER}`;
export const INVOICE_PATH = `${PATHS.finance}/invoices/:${ID_PARAMETER}`;
export const SHOPPING_ITEM_PATH = `${PATHS.shopping}/:${ID_PARAMETER}`;
export const ALERT_PATH = `${PATHS.alerts}/:${ID_PARAMETER}`;
export const APPOINTMENT_PATH = `${PATHS.calendar}/:${ID_PARAMETER}`;

function detailPath(area: string, id: string): string {
  return `${area}/${encodeURIComponent(id)}`;
}

export function projectPath(id: string): string {
  return detailPath(PATHS.projects, id);
}

export function taskPath(id: string): string {
  return detailPath(PATHS.tasks, id);
}

export function notePath(id: string): string {
  return detailPath(PATHS.notes, id);
}

export function appointmentPath(id: string): string {
  return detailPath(PATHS.calendar, id);
}

export function invoicePath(id: string): string {
  return detailPath(`${PATHS.finance}/invoices`, id);
}

export function contractPath(id: string): string {
  return detailPath(CONTRACTS_PATH, id);
}

export function shoppingItemPath(id: string): string {
  return detailPath(PATHS.shopping, id);
}

export function alertPath(id: string): string {
  return detailPath(PATHS.alerts, id);
}

export const QUICK_INPUT_ICON = SquarePen;

export const AREAS: readonly AreaDefinition[] = [
  { area: 'ask', icon: MessageCircleQuestion, available: true },
  { area: 'projects', icon: FolderKanban, available: true },
  { area: 'tasks', icon: SquareCheck, available: true },
  { area: 'notes', icon: StickyNote, available: true },
  { area: 'calendar', icon: Calendar, available: true },
  { area: 'shopping', icon: ShoppingCart, available: true },
  { area: 'finance', icon: Wallet, available: true },
  { area: 'monitoring', icon: Activity, available: false },
  { area: 'alerts', icon: TriangleAlert, available: true },
  { area: 'kafka', icon: RadioTower, available: true },
  { area: 'graph', icon: Network, available: true },
  /** Only in the local edition (see `isLocalMode`): there the user sets up the AI and the email sources. */
  { area: 'settings', icon: Settings, available: true },
];
