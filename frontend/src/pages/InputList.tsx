import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';

import type { InputStatusDto } from '../api';
import type { InputStore } from '../stores';
import { RelativeTime } from '../ui';
import { InputElements } from './InputElements';
import { InputText } from './InputText';

const STATUS_CLASSES: Record<InputStatusDto, string> = {
  RECEIVED: 'is-info is-light',
  QUEUED: 'is-info is-light',
  ANALYZED: 'is-success is-light',
  FAILED: 'is-danger is-light',
};

interface InputListProps {
  store: InputStore;
}

export const InputList = observer(function InputList({ store }: InputListProps) {
  const { t, i18n } = useTranslation();

  return (
    <section className="box inbound-event-list" aria-labelledby="inbound-event-list-title">
      <h2 id="inbound-event-list-title" className="title is-5">
        {t('quickInput.listTitle')}
      </h2>
      {store.connection === 'disconnected' && (
        <p className="notification is-warning is-light is-size-7" role="status">
          {t('quickInput.liveInterrupted')}
        </p>
      )}
      {store.loadError && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('quickInput.loadError')}</p>
          <button type="button" className="button is-small" onClick={() => void store.refresh()}>
            {t('quickInput.retry')}
          </button>
        </div>
      )}
      {store.retryError && (
        <p className="notification is-danger is-light" role="alert">
          {t('quickInput.retryFailed')}
        </p>
      )}
      {store.items.length === 0 && !store.loading && !store.loadError && (
        <p className="has-text-grey">{t('quickInput.empty')}</p>
      )}
      <ul className="inbound-events">
        {store.items.map((item) => (
          <li key={item.id} className="inbound-event">
            <InputText item={item} />
            <span className="inbound-event-time has-text-grey">
              <RelativeTime dateTime={item.createdDate} locale={i18n.language} />
            </span>
            <span className="inbound-event-status">
              <span className={`tag is-rounded ${STATUS_CLASSES[item.status]}`}>
                {t(`quickInput.status.${item.status}`)}
              </span>
              {item.waitingForAi && item.status === 'RECEIVED' && (
                <span className="is-size-7 has-text-grey">
                  {t(item.aiAddressUnknown ? 'quickInput.aiAddressUnknown' : 'quickInput.waitingForAi')}
                </span>
              )}
              {item.status === 'FAILED' && (
                <button type="button" className="button is-small" onClick={() => void store.retryAnalysis(item.id)}>
                  {t('quickInput.retryAnalysis')}
                </button>
              )}
            </span>
            <InputElements elements={item.elements} />
          </li>
        ))}
      </ul>
      {store.hasMore && (
        <button
          type="button"
          className={store.loading ? 'button is-fullwidth is-loading' : 'button is-fullwidth'}
          onClick={() => void store.loadMore()}
        >
          {t('quickInput.loadMore')}
        </button>
      )}
    </section>
  );
});
