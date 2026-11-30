import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

import { useStores, type TagKind } from '../stores';

export const ALL_TAGS_VALUE = '';

interface TagFilterProps {
  kind: TagKind;
  value: string | null;
  onChange: (tag: string | null) => void;
}

/** Limits a list to one tag of the shown life areas; by default all elements are listed. */
export const TagFilter = observer(function TagFilter({ kind, value, onChange }: TagFilterProps) {
  const { t } = useTranslation();
  const { tagSuggestionStore, lifeAreaStore } = useStores();
  const { query } = lifeAreaStore;
  const areaKey = query.area?.join() ?? '';
  const tags = tagSuggestionStore.tagsOf(kind);

  useEffect(() => {
    void tagSuggestionStore.load(kind, query);
    // The areas are compared by their content.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tagSuggestionStore, kind, areaKey]);

  // A tag that is no longer in use (or not loaded yet) stays selectable, so that the filter shows what applies.
  const options = value === null || tags.includes(value) ? tags : [value, ...tags];

  return (
    <div className="select is-small tag-filter">
      <select
        aria-label={t('tags.filterLabel')}
        value={value ?? ALL_TAGS_VALUE}
        onChange={(event) => {
          onChange(event.target.value === ALL_TAGS_VALUE ? null : event.target.value);
        }}
      >
        <option value={ALL_TAGS_VALUE}>{t('tags.all')}</option>
        {options.map((tag) => (
          <option key={tag} value={tag}>
            {tag}
          </option>
        ))}
      </select>
    </div>
  );
});
