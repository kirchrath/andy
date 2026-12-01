import { RadioTower, RefreshCw } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

import type { ClusterDto } from '../api';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';
import { LifeAreaIcon } from './LifeArea';

const ICON_SIZE = 20;
const SMALL_ICON_SIZE = 16;
/** andy-kafka has no live updates, so the status is reloaded in this interval. */
const REFRESH_SECONDS = 10;

export const KafkaSourcesPage = observer(function KafkaSourcesPage() {
  const { t } = useTranslation();
  const { clusterListStore: store } = useStores();

  useEffect(() => {
    void store.load();
    const timer = setInterval(() => void store.load(), REFRESH_SECONDS * 1000);
    return () => {
      clearInterval(timer);
    };
  }, [store]);

  return (
    <section className="page is-wide">
      <div className="element-heading">
        <h1 className="title">{t('kafkaSources.title')}</h1>
        <button type="button" className="button" onClick={() => void store.load()}>
          <RefreshCw size={SMALL_ICON_SIZE} aria-hidden="true" />
          <span>{t('kafkaSources.refresh')}</span>
        </button>
      </div>
      <p className="subtitle is-6 has-text-grey">{t('kafkaSources.lead')}</p>
      <section className="box element-list" aria-label={t('kafkaSources.title')}>
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('kafkaSources.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.load()}>
              {t('kafkaSources.retry')}
            </button>
          </div>
        )}
        {store.actionError && (
          <p className="notification is-danger is-light" role="alert">
            {t('kafkaSources.actionFailed')}
          </p>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t('kafkaSources.empty')}</p>
        )}
        <ul className="elements">
          {store.items.map((cluster) => (
            <ClusterEntry key={cluster.name} cluster={cluster} />
          ))}
        </ul>
      </section>
    </section>
  );
});

const ClusterEntry = observer(function ClusterEntry({ cluster }: { cluster: ClusterDto }) {
  const { t, i18n } = useTranslation();
  const { clusterListStore: store } = useStores();
  const failed = cluster.status === 'FAILED';

  return (
    <li className={cluster.enabled ? 'element' : 'element is-archived'}>
      <div className="element-link">
        <RadioTower className="has-text-grey" size={ICON_SIZE} aria-hidden="true" />
        <span className="element-body">
          <span className="element-title">{cluster.name}</span>
          <span className="element-summary has-text-grey">
            {t('kafkaSources.servers', { servers: cluster.bootstrapServers })}
          </span>
          <span className="element-summary has-text-grey">
            {t('kafkaSources.pattern', { pattern: cluster.topicPattern })}
          </span>
          <span className="element-meta has-text-grey">
            <LifeAreaIcon area={cluster.area} />
            {cluster.enabled && (
              <span className={failed ? 'tag is-danger is-light is-rounded' : 'tag is-light is-rounded'}>
                {t(`kafkaSources.status.${cluster.status}`)}
              </span>
            )}
            {cluster.lastPolledDate !== undefined && (
              <span>
                {t('kafkaSources.lastPolled')} <RelativeTime dateTime={cluster.lastPolledDate} locale={i18n.language} />
              </span>
            )}
            {failed && cluster.enabled && <span>{t('kafkaSources.failures', { count: cluster.failures })}</span>}
          </span>
          {failed && cluster.enabled && cluster.lastError !== undefined && (
            <span className="element-summary has-text-danger">{cluster.lastError}</span>
          )}
        </span>
        <button
          type="button"
          role="switch"
          aria-checked={cluster.enabled}
          aria-label={t('kafkaSources.enabledLabel', { name: cluster.name })}
          className={cluster.enabled ? 'button is-small is-primary' : 'button is-small'}
          onClick={() => void store.changeEnabled(cluster.name, !cluster.enabled)}
        >
          {cluster.enabled ? t('kafkaSources.on') : t('kafkaSources.off')}
        </button>
      </div>
    </li>
  );
});
