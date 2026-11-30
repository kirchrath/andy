import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';
import { AiSettingForm } from './AiSettings';
import { MailAccountSettings, MailDirectorySettings } from './MailSettings';

export const SettingsPage = observer(function SettingsPage() {
  const { t } = useTranslation();
  const { settingsStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  return (
    <section className="page">
      <h1 className="title">{t('settings.title')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('settings.lead')}</p>
      {store.loadError && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('settings.loadError')}</p>
          <button type="button" className="button is-small" onClick={() => void store.load()}>
            {t('settings.retry')}
          </button>
        </div>
      )}
      {store.actionError && (
        <p className="notification is-danger is-light" role="alert">
          {t('settings.actionFailed')}
        </p>
      )}
      <h2 className="title is-4">{t('settings.ai.title')}</h2>
      <p className="subtitle is-6 has-text-grey">{t('settings.ai.lead')}</p>
      {store.aiMissing && (
        <p className="notification is-warning is-light" role="status">
          {t('settings.ai.noAnalysis')}
        </p>
      )}
      {store.aiItems.map((item) => (
        <AiSettingForm key={`${item.area}-${JSON.stringify(item.data)}`} item={item} />
      ))}
      <h2 className="title is-4">{t('settings.mail.title')}</h2>
      <p className="subtitle is-6 has-text-grey">{t('settings.mail.lead')}</p>
      <MailAccountSettings />
      <MailDirectorySettings />
    </section>
  );
});
