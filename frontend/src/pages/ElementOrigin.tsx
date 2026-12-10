import { Sparkles } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const ICON_SIZE = 16;

type ElementSource = 'MANUAL' | 'MAIL' | 'CALENDAR' | 'CONTRACT' | 'INVOICE';

interface ElementOriginProps {
  source: ElementSource;
  /** The email an element was recognized in; missing for the other sources. */
  origin: { from?: string; subject?: string } | undefined;
}

/** The origin of an element on its detail page: the source of the input and, for emails, sender and subject. */
export function ElementOrigin({ source, origin }: ElementOriginProps) {
  const { t } = useTranslation();

  return (
    <>
      <p className="element-origin">
        <Sparkles size={ICON_SIZE} aria-hidden="true" />
        <span>{t(`elementOrigin.${source}`)}</span>
      </p>
      {origin?.from !== undefined && (
        <p className="is-size-7 has-text-grey">{t('elementOrigin.from', { from: origin.from })}</p>
      )}
      {origin?.subject !== undefined && (
        <p className="is-size-7 has-text-grey">{t('elementOrigin.subject', { subject: origin.subject })}</p>
      )}
    </>
  );
}
