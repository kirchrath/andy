import { observer } from 'mobx-react-lite';
import { useEffect, useState, type KeyboardEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { LifeAreaDto } from '../api';
import { useStores, type TagKind } from '../stores';
import { MAX_TAG_LENGTH, MAX_TAGS, normalizeTag } from './tagInput';

interface TagEditorProps {
  id: string;
  kind: TagKind;
  /** The tags in use in this area are suggested. */
  area: LifeAreaDto;
  value: readonly string[];
  onChange: (tags: string[]) => void;
  help?: string;
}

/** Chips of the tags of an element with an input to add more; tags known in the area are suggested. */
export const TagEditor = observer(function TagEditor({ id, kind, area, value, onChange, help }: TagEditorProps) {
  const { t } = useTranslation();
  const { tagSuggestionStore } = useStores();
  const [draft, setDraft] = useState('');
  const listId = `${id}-suggestions`;

  useEffect(() => {
    void tagSuggestionStore.load(kind, { area: [area] });
  }, [tagSuggestionStore, kind, area]);

  const add = () => {
    const tag = normalizeTag(draft);
    setDraft('');
    if (tag !== '' && !value.includes(tag) && value.length < MAX_TAGS) {
      onChange([...value, tag]);
    }
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Enter' || event.key === ',') {
      event.preventDefault();
      add();
    }
  };

  const suggestions = tagSuggestionStore.tagsOf(kind).filter((tag) => !value.includes(tag));

  return (
    <div className="field">
      <label className="label" htmlFor={id}>
        {t('tags.fieldLabel')}
      </label>
      <div className="tag-editor-chips">
        {value.map((tag) => (
          <span key={tag} className="tag is-rounded is-medium tag-mark">
            <span>{tag}</span>
            <button
              type="button"
              className="delete is-small"
              aria-label={t('tags.remove', { tag })}
              onClick={() => {
                onChange(value.filter((other) => other !== tag));
              }}
            />
          </span>
        ))}
      </div>
      <div className="control">
        <input
          id={id}
          className="input"
          list={listId}
          value={draft}
          maxLength={MAX_TAG_LENGTH}
          disabled={value.length >= MAX_TAGS}
          placeholder={t('tags.placeholder')}
          onChange={(event) => {
            setDraft(event.target.value);
          }}
          onKeyDown={onKeyDown}
          onBlur={add}
        />
        <datalist id={listId}>
          {suggestions.map((tag) => (
            <option key={tag} value={tag} />
          ))}
        </datalist>
      </div>
      <p className="help">{help ?? t('tags.help', { max: MAX_TAGS })}</p>
    </div>
  );
});
