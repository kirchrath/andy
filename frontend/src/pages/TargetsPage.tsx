import { Plus } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { TargetDto } from '../api';
import { NEW_TARGET_PATH, targetPath } from '../navigation';
import { useStores } from '../stores';
import { SettingsLoadMessage, SettingsTabs } from './SettingsTabs';
import { isConsentTarget } from './targetFields';

const ICON_SIZE = 18;

export const TargetsPage = observer(function TargetsPage() {
  const { t } = useTranslation();
  const { targetStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  return (
    <section className="page">
      <SettingsTabs />
      <p className="has-text-grey">{t('targets.intro')}</p>
      <div className="element-list-toolbar">
        <Link className="button is-primary" to={NEW_TARGET_PATH}>
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('targets.new')}</span>
        </Link>
      </div>
      {store.error === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('targets.error.failed')}
        </p>
      )}
      {store.loadState === 'loaded' || store.items.length > 0 ? (
        <section className="box" aria-label={t('settings.targets')}>
          {store.items.length === 0 && <p className="has-text-grey">{t('targets.empty')}</p>}
          <ul className="sources">
            {store.items.map((item) => (
              <TargetEntry key={item.id} target={item} />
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

const TargetEntry = observer(function TargetEntry({ target }: { target: TargetDto }) {
  const { t } = useTranslation();
  const { targetStore: store } = useStores();
  const consent = isConsentTarget(target.type);
  const result = store.result(target.id);

  return (
    <li className="source">
      <div className="source-body">
        <Link className="has-text-weight-semibold" to={targetPath(target.id)}>
          {target.name}
        </Link>
        <span className="is-size-7 has-text-grey">
          {t(`targets.type.${target.type}`)} · {t(`targets.kind.${target.kind}`)}
          {consent && ` · ${t(target.passwordSet ? 'sources.connected' : 'sources.notConnected')}`}
          {target.paused && ` · ${t('targets.paused')}`}
        </span>
        {result !== undefined && (
          <span className={result.success ? 'is-size-7 has-text-success' : 'is-size-7 has-text-danger'} role="status">
            {t(result.success ? 'sources.testOk' : 'sources.testFailed', { message: result.message ?? '' })}
          </span>
        )}
      </div>
      <div className="buttons">
        {consent && (
          <button type="button" className="button is-small" onClick={() => void store.connect(target.id)}>
            {t(target.passwordSet ? 'sources.reconnect' : 'sources.connect')}
          </button>
        )}
        <button
          type="button"
          className={store.isTesting(target.id) ? 'button is-small is-loading' : 'button is-small'}
          onClick={() => void store.test(target.id)}
        >
          {t('sources.test')}
        </button>
      </div>
    </li>
  );
});
