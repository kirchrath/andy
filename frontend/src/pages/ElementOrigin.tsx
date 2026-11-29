import { Sparkles } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const ICON_SIZE = 16;

interface ElementOriginProps {
  /** Where the input of the element came from; missing for elements from before the origin was kept. */
  origin: { source: 'MANUAL' | 'MAIL' | 'KAFKA'; from?: string; subject?: string } | undefined;
}

/** The origin of an element on its detail page: the source of the input and, for emails, sender and subject; for Kafka messages, cluster and topic. */
export function ElementOrigin({ origin }: ElementOriginProps) {
  const { t } = useTranslation();

  return (
    <>
      <p className="element-origin">
        <Sparkles size={ICON_SIZE} aria-hidden="true" />
        <span>{t(`elementOrigin.${origin?.source ?? 'unknown'}`)}</span>
      </p>
      {origin?.from !== undefined && (
        <p className="is-size-7 has-text-grey">
          {origin.source === 'KAFKA'
            ? t('elementOrigin.cluster', { cluster: origin.from })
            : t('elementOrigin.from', { from: origin.from })}
        </p>
      )}
      {origin?.subject !== undefined && (
        <p className="is-size-7 has-text-grey">
          {origin.source === 'KAFKA'
            ? t('elementOrigin.topic', { topic: origin.subject })
            : t('elementOrigin.subject', { subject: origin.subject })}
        </p>
      )}
    </>
  );
}
