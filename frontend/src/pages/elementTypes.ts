import {
  CalendarDays,
  FileText,
  Receipt,
  ShoppingCart,
  Sparkles,
  SquareCheck,
  StickyNote,
  TriangleAlert,
  type LucideIcon,
} from 'lucide-react';

import type { AndyElementTypeDto } from '../api';

export const AUTOMATIC = 'AUTOMATIC';
export type TypeChoice = AndyElementTypeDto | typeof AUTOMATIC;
export const AUTOMATIC_ICON = Sparkles;

export const ELEMENT_TYPE_ICONS: Record<AndyElementTypeDto, LucideIcon> = {
  TASK: SquareCheck,
  APPOINTMENT: CalendarDays,
  INVOICE: Receipt,
  CONTRACT: FileText,
  SHOPPING_ITEM: ShoppingCart,
  ALERT: TriangleAlert,
  NOTE: StickyNote,
};

/** Order of the type chips, as in the wireframes. */
export const ELEMENT_TYPE_ORDER: readonly AndyElementTypeDto[] = [
  'TASK',
  'APPOINTMENT',
  'INVOICE',
  'CONTRACT',
  'SHOPPING_ITEM',
  'ALERT',
  'NOTE',
];
