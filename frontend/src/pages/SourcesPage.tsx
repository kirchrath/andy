import { Plus } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { SourceDto } from '../api';
import { NEW_SOURCE_PATH, sourcePath } from '../navigation';
import { useStores } from '../stores';
import { sourceFields } from './sourceFields';
import { SettingsLoadMessage, SettingsTabs } from './SettingsTabs';

const ICON_SIZE = 18;

export const SourcesPage = observer(function SourcesPage() {
  const { t } = useTranslation();
  const { sourceStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  return (
    <section className="page">
      <SettingsTabs />
      <p className="has-text-grey">{t('sources.intro')}</p>
      <div className="element-list-toolbar">
        <Link className="button is-primary" to={NEW_SOURCE_PATH}>
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('sources.new')}</span>
        </Link>
      </div>
      {store.error === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('sources.failed')}
        </p>
      )}
      {store.loadState === 'loaded' || store.items.length > 0 ? (
        <section className="box" aria-label={t('settings.sources')}>
          {store.items.length === 0 && <p className="has-text-grey">{t('sources.empty')}</p>}
          <ul className="sources">
            {store.items.map((item) => (
              <SourceEntry key={item.id} source={item} />
            ))}
          </ul>
        </section>
      ) : (
        <SettingsLoadMessage
          state={store.loadState === 'failed' ? 'failed' : 'loading'}
          onRetry={() => void store.load()}
        />
      )}
    </section>
  );
});

const SourceEntry = observer(function SourceEntry({ source }: { source: SourceDto }) {
  const { t } = useTranslation();
  const { sourceStore: store } = useStores();
  const consent = sourceFields(source.type).consent;
  const result = store.result(source.id);

  return (
    <li className="source">
      <div className="source-body">
        <Link className="has-text-weight-semibold" to={sourcePath(source.id)}>
          {source.name}
        </Link>
        <span className="is-size-7 has-text-grey">
          {t(`sources.type.${source.type}`)} · {source.username}
          {consent && ` · ${t(source.passwordSet ? 'sources.connected' : 'sources.notConnected')}`}
        </span>
        {result !== undefined && (
          <span className={result.success ? 'is-size-7 has-text-success' : 'is-size-7 has-text-danger'} role="status">
            {t(result.success ? 'sources.testOk' : 'sources.testFailed', { message: result.message ?? '' })}
          </span>
        )}
      </div>
      <div className="buttons">
        {consent && (
          <button type="button" className="button is-small" onClick={() => void store.connect(source.id)}>
            {t(source.passwordSet ? 'sources.reconnect' : 'sources.connect')}
          </button>
        )}
        <button
          type="button"
          className={store.isTesting(source.id) ? 'button is-small is-loading' : 'button is-small'}
          onClick={() => void store.test(source.id)}
        >
          {t('sources.test')}
        </button>
      </div>
    </li>
  );
});
