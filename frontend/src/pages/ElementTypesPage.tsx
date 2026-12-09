import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';
import { SettingsLoadMessage, SettingsTabs } from './SettingsTabs';

export const ElementTypesPage = observer(function ElementTypesPage() {
  const { t } = useTranslation();
  const { elementTypeStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  const loaded = store.loadState === 'loaded';

  return (
    <section className="page">
      <SettingsTabs />
      {!loaded && <SettingsLoadMessage state={store.loadState} onRetry={() => void store.load()} />}
      {loaded && (
        <section className="box" aria-label={t('elementTypes.listLabel')}>
          <p className="has-text-grey">{t('elementTypes.intro')}</p>
          {store.error && (
            <p className="notification is-danger is-light" role="alert">
              {t('elementTypes.error')}
            </p>
          )}
          {store.items.map((item) => (
            <div className="field" key={item.type}>
              <label className="checkbox">
                <input
                  type="checkbox"
                  checked={item.active}
                  disabled={store.isPending(item.type)}
                  onChange={(event) => void store.setActive(item.type, event.target.checked)}
                />{' '}
                {t(`elementTypes.type.${item.type}`)}
              </label>
            </div>
          ))}
          {!store.items.some((item) => item.active) && <p className="help is-warning">{t('elementTypes.none')}</p>}
        </section>
      )}
    </section>
  );
});
