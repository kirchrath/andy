import { LogOut } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { useAuth } from 'react-oidc-context';
import { Link, Outlet } from 'react-router';

import { changeLanguage, LANGUAGES, type Language } from '../i18n';
import { PATHS } from '../paths';
import { LanguageSwitch } from '../ui';

const ICON_SIZE = 16;

export function AppLayout() {
  const { t, i18n } = useTranslation();
  const auth = useAuth();
  const profile = auth.user?.profile;
  const userName = profile?.email ?? profile?.preferred_username ?? '';

  return (
    <div className="admin-shell">
      <header className="admin-header">
        <Link to={PATHS.tenants} className="brand title is-5 mb-0">
          {t('app.title')}
        </Link>
        <div className="admin-header-end">
          <LanguageSwitch<Language>
            label={t('language.label')}
            options={LANGUAGES.map((language) => ({
              value: language,
              short: language.toUpperCase(),
              label: t(`language.${language}`),
            }))}
            value={i18n.language as Language}
            onChange={(language) => void changeLanguage(language)}
          />
          <span className="has-text-grey is-size-7">{userName}</span>
          <button type="button" className="button is-small" onClick={() => void auth.signoutRedirect()}>
            <LogOut size={ICON_SIZE} aria-hidden="true" />
            <span>{t('auth.logout')}</span>
          </button>
        </div>
      </header>
      <main className="admin-content">
        <Outlet />
      </main>
    </div>
  );
}
