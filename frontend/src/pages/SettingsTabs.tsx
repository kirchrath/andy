import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { NavLink } from 'react-router';

import {
  AI_SETTINGS_PATH,
  ELEMENT_TYPES_PATH,
  OAUTH_SETTINGS_PATH,
  SOURCES_PATH,
  TARGETS_PATH,
  TENANTS_PATH,
} from '../navigation';
import { useStores } from '../stores';

/** The tab of the tenants, which are managed in the local edition only. */
const TenantsTab = observer(function TenantsTab() {
  const { t } = useTranslation();
  const { tenantStore } = useStores();
  return tenantStore.manageable ? (
    <li>
      <NavLink to={TENANTS_PATH}>{t('settings.tenants')}</NavLink>
    </li>
  ) : null;
});

/** The tabs of the settings area. */
export function SettingsTabs() {
  const { t } = useTranslation();
  return (
    <>
      <h1 className="title">{t('navigation.settings')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('settings.lead')}</p>
      <nav className="tabs area-tabs" aria-label={t('settings.tabsLabel')}>
        <ul>
          <li>
            <NavLink to={SOURCES_PATH}>{t('settings.sources')}</NavLink>
          </li>
          <li>
            <NavLink to={TARGETS_PATH}>{t('settings.targets')}</NavLink>
          </li>
          <li>
            <NavLink to={AI_SETTINGS_PATH}>{t('settings.ai')}</NavLink>
          </li>
          <li>
            <NavLink to={OAUTH_SETTINGS_PATH}>{t('settings.oauth')}</NavLink>
          </li>
          <li>
            <NavLink to={ELEMENT_TYPES_PATH}>{t('settings.elementTypes')}</NavLink>
          </li>
          <TenantsTab />
        </ul>
      </nav>
    </>
  );
}

interface SettingsStateProps {
  state: 'idle' | 'loading' | 'loaded' | 'failed' | 'forbidden';
  onRetry: () => void;
}

/** What is shown instead of a setting that is not loaded: progress, the owner notice or the error. */
export function SettingsLoadMessage({ state, onRetry }: SettingsStateProps) {
  const { t } = useTranslation();
  if (state === 'forbidden') {
    return <p className="notification is-warning is-light">{t('settings.ownerOnly')}</p>;
  }
  if (state === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('settings.loadError')}</p>
        <button type="button" className="button is-small" onClick={onRetry}>
          {t('settings.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('settings.loading')} />;
}
