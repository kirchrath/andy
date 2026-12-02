import { Mail } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useRef, useState, type DragEvent } from 'react';
import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';

const ICON_SIZE = 18;
const FILE_INPUT_ID = 'email-drop-input';

/** The area where the user drops email files (.eml, .msg) or chooses them; they land in the life area of the quick input. */
export const EmailDropZone = observer(function EmailDropZone() {
  const { t } = useTranslation();
  const { emailImportStore: store, lifeAreaStore } = useStores();
  const [over, setOver] = useState(false);
  const input = useRef<HTMLInputElement>(null);

  const drop = (event: DragEvent) => {
    event.preventDefault();
    setOver(false);
    void store.importFiles([...event.dataTransfer.files]);
  };

  return (
    <section className="box email-drop-box" aria-label={t('quickInput.drop.title')}>
      <div
        className={over ? 'email-drop is-over' : 'email-drop'}
        onDragOver={(event) => {
          event.preventDefault();
          setOver(true);
        }}
        onDragLeave={() => {
          setOver(false);
        }}
        onDrop={drop}
      >
        <Mail size={ICON_SIZE} aria-hidden="true" />
        <span className="email-drop-text">
          <strong>{t('quickInput.drop.title')}</strong>
          <span className="help">{t('quickInput.drop.hint', { area: t(`lifeArea.${lifeAreaStore.inputArea}`) })}</span>
        </span>
        <label className={store.importing ? 'button is-small is-loading' : 'button is-small'} htmlFor={FILE_INPUT_ID}>
          {t('quickInput.drop.choose')}
        </label>
        <input
          ref={input}
          id={FILE_INPUT_ID}
          className="email-drop-input"
          type="file"
          multiple
          accept=".eml,.msg"
          onChange={(event) => {
            void store.importFiles([...(event.target.files as FileList)]);
            // The same file can be chosen again afterwards.
            event.target.value = '';
          }}
        />
      </div>
      {store.result !== null && (
        <div className="notification is-success is-light" role="status">
          <button
            type="button"
            className="delete"
            aria-label={t('quickInput.drop.close')}
            onClick={() => {
              store.clear();
            }}
          />
          <p>{t('quickInput.drop.result', { imported: store.result.imported, known: store.result.alreadyKnown })}</p>
          {store.result.failed.length > 0 && (
            <p className="has-text-danger">
              {t('quickInput.drop.unreadable', { names: store.result.failed.join(', ') })}
            </p>
          )}
        </div>
      )}
      {store.error !== null && (
        <p className="notification is-danger is-light" role="alert">
          {t(`quickInput.drop.errors.${store.error}`)}
        </p>
      )}
    </section>
  );
});
