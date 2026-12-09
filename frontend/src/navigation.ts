import {
  Calendar,
  FolderKanban,
  MessageCircleQuestionMark,
  Network,
  Settings,
  ShoppingCart,
  SquareCheck,
  SquarePen,
  StickyNote,
  Wallet,
  type LucideIcon,
} from 'lucide-react';

import type { AskKindDto, NotificationKindDto } from './api';

export const PATHS = {
  quickInput: '/',
  projects: '/projects',
  tasks: '/tasks',
  notes: '/notes',
  calendar: '/calendar',
  shopping: '/shopping',
  finance: '/finance',
  graph: '/graph',
  ask: '/ask',
  settings: '/settings',
} as const;

export type Area = Exclude<keyof typeof PATHS, 'quickInput'>;

export interface AreaDefinition {
  area: Area;
  icon: LucideIcon;
}

/** Detail pages of the elements: `<area>/:id`. */
export const ID_PARAMETER = 'id';
export const PROJECT_PATH = `${PATHS.projects}/:${ID_PARAMETER}`;
export const NEW_PROJECT_PATH = `${PATHS.projects}/new`;
export const TASK_PATH = `${PATHS.tasks}/:${ID_PARAMETER}`;
export const NOTE_PATH = `${PATHS.notes}/:${ID_PARAMETER}`;
export const APPOINTMENT_PATH = `${PATHS.calendar}/:${ID_PARAMETER}`;
/** The messages of the member; not an area of the navigation but reached by the bell in the header. */
export const NOTIFICATIONS_PATH = '/notifications';
export const SOURCES_PATH = `${PATHS.settings}/sources`;
export const NEW_SOURCE_PATH = `${SOURCES_PATH}/new`;
export const SOURCE_PATH = `${SOURCES_PATH}/:${ID_PARAMETER}`;
export const TARGETS_PATH = `${PATHS.settings}/targets`;
export const NEW_TARGET_PATH = `${TARGETS_PATH}/new`;
export const TARGET_PATH = `${TARGETS_PATH}/:${ID_PARAMETER}`;
export const AI_SETTINGS_PATH = `${PATHS.settings}/ai`;
export const OAUTH_SETTINGS_PATH = `${PATHS.settings}/oauth`;
export const TENANTS_PATH = `${PATHS.settings}/tenants`;
export const ELEMENT_TYPES_PATH = `${PATHS.settings}/element-types`;
export const CONTRACTS_PATH = `${PATHS.finance}/contracts`;
export const INVOICES_PATH = `${PATHS.finance}/invoices`;
export const CONTRACT_PATH = `${CONTRACTS_PATH}/:${ID_PARAMETER}`;
export const NEW_CONTRACT_PATH = `${CONTRACTS_PATH}/new`;
export const INVOICE_PATH = `${INVOICES_PATH}/:${ID_PARAMETER}`;
export const NEW_INVOICE_PATH = `${INVOICES_PATH}/new`;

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

export const QUICK_INPUT_ICON = SquarePen;

export const AREAS: readonly AreaDefinition[] = [
  { area: 'projects', icon: FolderKanban },
  { area: 'tasks', icon: SquareCheck },
  { area: 'notes', icon: StickyNote },
  { area: 'calendar', icon: Calendar },
  { area: 'shopping', icon: ShoppingCart },
  { area: 'finance', icon: Wallet },
  { area: 'graph', icon: Network },
  { area: 'ask', icon: MessageCircleQuestionMark },
  { area: 'settings', icon: Settings },
];

export function sourcePath(id: string): string {
  return detailPath(SOURCES_PATH, id);
}

export function targetPath(id: string): string {
  return detailPath(TARGETS_PATH, id);
}

export function contractPath(id: string): string {
  return detailPath(CONTRACTS_PATH, id);
}

export function invoicePath(id: string): string {
  return detailPath(INVOICES_PATH, id);
}

/** Where a message is dealt with. */
export function notificationFixPath(kind: NotificationKindDto): string {
  return kind === 'SOURCE_RECONNECT' ? SOURCES_PATH : TARGETS_PATH;
}

const SOURCE_PATHS: Record<AskKindDto, (id: string) => string> = {
  TASK: taskPath,
  NOTE: notePath,
  APPOINTMENT: appointmentPath,
  CONTRACT: contractPath,
  INVOICE: invoicePath,
  PROJECT: projectPath,
};

/** The page of an item an answer rests on. */
export function askSourcePath(kind: AskKindDto, id: string): string {
  return SOURCE_PATHS[kind](id);
}
