import {
  Calendar,
  FolderKanban,
  Network,
  ShoppingCart,
  SquareCheck,
  SquarePen,
  StickyNote,
  Wallet,
  type LucideIcon,
} from 'lucide-react';

export const PATHS = {
  quickInput: '/',
  projects: '/projects',
  tasks: '/tasks',
  notes: '/notes',
  calendar: '/calendar',
  shopping: '/shopping',
  finance: '/finance',
  graph: '/graph',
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

export const QUICK_INPUT_ICON = SquarePen;

export const AREAS: readonly AreaDefinition[] = [
  { area: 'projects', icon: FolderKanban, available: true },
  { area: 'tasks', icon: SquareCheck, available: true },
  { area: 'notes', icon: StickyNote, available: true },
  { area: 'calendar', icon: Calendar, available: true },
  { area: 'shopping', icon: ShoppingCart, available: false },
  { area: 'finance', icon: Wallet, available: false },
  { area: 'graph', icon: Network, available: true },
];
