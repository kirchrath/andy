import { Download, Trash2, Upload } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useRef, type ChangeEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { DocumentOwnerTypeDto } from '../api';
import { useStores } from '../stores';

const ICON_SIZE = 14;
const KIBIBYTE = 1024;

/** Size of a file in a readable unit, e.g. `2,0 KB`. */
function formatSize(bytes: number, locale: string): string {
  const units = ['B', 'KB', 'MB', 'GB'];
  let value = bytes;
  let unit = 0;
  while (value >= KIBIBYTE && unit < units.length - 1) {
    value /= KIBIBYTE;
    unit += 1;
  }
  const format = new Intl.NumberFormat(locale, { maximumFractionDigits: unit === 0 ? 0 : 1 });
  return `${format.format(value)} ${units[unit] as string}`;
}

interface DocumentCardProps {
  ownerType: DocumentOwnerTypeDto;
  ownerId: string;
}

/** The files of a contract or invoice: download, delete and upload by file choice. */
export const DocumentCard = observer(function DocumentCard({ ownerType, ownerId }: DocumentCardProps) {
  const { t, i18n } = useTranslation();
  const { documentStore: store } = useStores();
  const input = useRef<HTMLInputElement>(null);

  useEffect(() => {
    void store.load(ownerType, ownerId);
  }, [store, ownerType, ownerId]);

  const upload = async (event: ChangeEvent<HTMLInputElement>) => {
    const files = [...(event.target.files as FileList)];
    event.target.value = '';
    for (const file of files) {
      await store.upload(file);
    }
  };

  return (
    <section className="box" aria-labelledby="documents-title">
      <div className="element-heading">
        <h2 id="documents-title" className="title is-6">
          {t('documents.title')}
        </h2>
        <button
          type="button"
          className={store.busy ? 'button is-small is-loading' : 'button is-small'}
          onClick={() => input.current?.click()}
        >
          <Upload size={ICON_SIZE} aria-hidden="true" />
          <span>{t('documents.upload')}</span>
        </button>
        <input
          ref={input}
          className="file-input-hidden"
          type="file"
          multiple
          aria-label={t('documents.choose')}
          tabIndex={-1}
          onChange={(event) => void upload(event)}
        />
      </div>
      {store.error !== null && (
        <p className="notification is-danger is-light" role="alert">
          {t(`documents.error.${store.error}`)}
        </p>
      )}
      {store.documents.length === 0 && store.error === null && <p className="has-text-grey">{t('documents.empty')}</p>}
      <ul className="documents">
        {store.documents.map((document) => (
          <li key={document.id} className="document">
            <span className="document-name">{document.fileName}</span>
            <span className="is-size-7 has-text-grey">{formatSize(document.size, i18n.language)}</span>
            <button
              type="button"
              className="button is-small is-ghost"
              aria-label={t('documents.download', { name: document.fileName })}
              onClick={() => void store.download(document)}
            >
              <Download size={ICON_SIZE} aria-hidden="true" />
            </button>
            <button
              type="button"
              className="button is-small is-ghost"
              aria-label={t('documents.remove', { name: document.fileName })}
              onClick={() => void store.remove(document)}
            >
              <Trash2 size={ICON_SIZE} aria-hidden="true" />
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
});
