import { Calendar, FileText, Receipt, ShoppingCart, SquareCheck, StickyNote, type LucideIcon } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { ElementTypeDto, InputElementDto } from '../api';
import { appointmentPath, contractPath, invoicePath, notePath, PATHS, taskPath } from '../navigation';

const ICON_SIZE = 16;

const ICONS: Record<ElementTypeDto, LucideIcon> = {
  TASK: SquareCheck,
  APPOINTMENT: Calendar,
  NOTE: StickyNote,
  SHOPPING: ShoppingCart,
  CONTRACT: FileText,
  INVOICE: Receipt,
};

/** Items of the shopping list have no page of their own; they lead to the list. */
function pathOf({ type, id }: InputElementDto): string {
  switch (type) {
    case 'TASK':
      return taskPath(id);
    case 'APPOINTMENT':
      return appointmentPath(id);
    case 'NOTE':
      return notePath(id);
    case 'CONTRACT':
      return contractPath(id);
    case 'INVOICE':
      return invoicePath(id);
    case 'SHOPPING':
      return PATHS.shopping;
  }
}

/** What the analysis found in an input, as one symbol per element that opens it; the title is the tooltip. */
export function InputElements({ elements }: { elements: InputElementDto[] }) {
  const { t } = useTranslation();
  if (elements.length === 0) {
    return null;
  }
  return (
    <div className="inbound-event-elements" role="group" aria-label={t('quickInput.elements')}>
      {elements.map((element) => {
        const Icon = ICONS[element.type];
        const label = `${t(`quickInput.element.${element.type}`)}: ${element.title}`;
        return (
          <Link
            key={element.id}
            className="tag is-rounded is-light"
            to={pathOf(element)}
            title={label}
            aria-label={label}
          >
            <Icon size={ICON_SIZE} aria-hidden="true" />
          </Link>
        );
      })}
    </div>
  );
}
