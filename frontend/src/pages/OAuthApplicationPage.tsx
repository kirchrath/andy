import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { OAuthApplicationDto, OAuthApplicationUpdateDto } from '../api';
import { useStores } from '../stores';
import { FormField } from './FormField';
import { SettingsLoadMessage, SettingsTabs } from './SettingsTabs';

const MAX_LENGTH = 500;

export const OAuthApplicationPage = observer(function OAuthApplicationPage() {
  const { oauthApplicationStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  return (
    <section className="page">
      <SettingsTabs />
      {store.loadState === 'loaded' ? (
        // A new version resets the form to the stored state; the secret is never part of it.
        <GoogleApplicationForm
          key={store.applicationOf('GOOGLE')?.audit.version ?? 0}
          application={store.applicationOf('GOOGLE')}
        />
      ) : (
        <SettingsLoadMessage state={store.loadState} onRetry={() => void store.load()} />
      )}
    </section>
  );
});

const GoogleApplicationForm = observer(function GoogleApplicationForm({
  application,
}: {
  application: OAuthApplicationDto | undefined;
}) {
  const { t } = useTranslation();
  const { oauthApplicationStore: store } = useStores();
  const [clientId, setClientId] = useState(application?.clientId ?? '');
  const [clientSecret, setClientSecret] = useState('');
  const [clientIdMissing, setClientIdMissing] = useState(false);

  const submit = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedId = clientId.trim();
    setClientIdMissing(trimmedId === '');
    if (trimmedId === '') {
      return;
    }
    const update: OAuthApplicationUpdateDto = { clientId: trimmedId };
    if (clientSecret !== '') {
      update.clientSecret = clientSecret;
    }
    await store.save('GOOGLE', update);
  };

  return (
    <form
      className="box element-form"
      aria-label={t('oauthApplication.formLabel')}
      noValidate
      onSubmit={(e) => void submit(e)}
    >
      <p className="has-text-grey">{t('oauthApplication.intro')}</p>
      <p className="help">
        {t('oauthApplication.redirectHelp', { url: `${window.location.origin}/api/andy/oauth/callback` })}
      </p>
      <FormField
        id="oauth-client-id"
        label={t('oauthApplication.clientIdLabel')}
        value={clientId}
        maxLength={MAX_LENGTH}
        error={clientIdMissing ? t('oauthApplication.clientIdMissing') : undefined}
        onChange={(value) => {
          setClientId(value);
          setClientIdMissing(false);
        }}
      />
      <FormField
        id="oauth-client-secret"
        label={t('oauthApplication.clientSecretLabel')}
        type="password"
        value={clientSecret}
        maxLength={MAX_LENGTH}
        onChange={setClientSecret}
      />
      <p className="help">
        {t(application?.clientSecretSet === true ? 'oauthApplication.secretSet' : 'oauthApplication.secretNotSet')}
      </p>
      {store.saveError !== null && (
        <p className="notification is-danger is-light" role="alert">
          {t(`oauthApplication.${store.saveError}`)}
        </p>
      )}
      <div className="buttons is-right">
        <button
          type="button"
          className="button is-danger is-light"
          disabled={application === undefined || store.saving}
          onClick={() => void store.remove('GOOGLE')}
        >
          {t('oauthApplication.remove')}
        </button>
        <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('oauthApplication.save')}
        </button>
      </div>
    </form>
  );
});
