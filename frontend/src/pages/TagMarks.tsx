import { Tag } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const ICON_SIZE = 12;

/** The tags of an element in a list entry or its details; nothing when it has none. */
export function TagMarks({ tags }: { tags: readonly string[] }) {
  const { t } = useTranslation();
  if (tags.length === 0) {
    return null;
  }
  return (
    <span className="tag-marks" aria-label={t('tags.label')}>
      {tags.map((tag) => (
        <span key={tag} className="tag is-rounded is-light tag-mark">
          <Tag size={ICON_SIZE} aria-hidden="true" />
          <span>{tag}</span>
        </span>
      ))}
    </span>
  );
}
