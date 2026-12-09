import { CircleUser, LogOut, Menu, PanelLeftClose, PanelLeftOpen } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from 'react-oidc-context';
import { Link, Outlet, useNavigate } from 'react-router';

import { changeLanguage, LANGUAGES, type Language } from '../i18n';
import { isLocalMode } from '../auth';
import { appointmentPath, AREAS, PATHS, QUICK_INPUT_ICON, taskPath } from '../navigation';
import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { useStores } from '../stores';
import { AppShell, LanguageSwitch, Logo, UserMenu } from '../ui';
import { NotificationBell } from './NotificationBell';
import { NotificationSettings } from './NotificationSettings';
import { TenantSwitch } from './TenantSwitch';

const ICON_SIZE = 20;
const COLLAPSED = 'true';

export function AppLayout() {
  const { t, i18n } = useTranslation();
  const auth = useAuth();
  const { projectCatalogStore, taskNotificationStore, appointmentReminderStore, notificationListStore } = useStores();
  const navigate = useNavigate();
  const profile = auth.user?.profile;
  const userName = profile?.given_name ?? profile?.preferred_username ?? '';
  const [collapsed, setCollapsed] = useState(() => readPreference(STORAGE_KEYS.navigationCollapsed) === COLLAPSED);
  const QuickInputIcon = QUICK_INPUT_ICON;

  // The project names for selections and marks are needed on every page.
  useEffect(() => {
    projectCatalogStore.start();
    return () => {
      void projectCatalogStore.stop();
    };
  }, [projectCatalogStore]);

  // The messages of the member are counted by the bell on every page.
  useEffect(() => {
    void notificationListStore.load();
    notificationListStore.connect();
    return () => {
      void notificationListStore.disconnect();
    };
  }, [notificationListStore]);

  // New tasks and appointments about to begin are announced on every page.
  useEffect(() => {
    taskNotificationStore.start((id) => {
      window.focus();
      void navigate(taskPath(id));
    });
    appointmentReminderStore.start((id) => {
      window.focus();
      void navigate(appointmentPath(id));
    });
    return () => {
      void taskNotificationStore.stop();
      void appointmentReminderStore.stop();
    };
  }, [taskNotificationStore, appointmentReminderStore, navigate]);

  const brand = (
    <Link to={PATHS.quickInput} className="brand">
      <Logo />
      <span>{t('app.name')}</span>
    </Link>
  );

  const languageOptions = LANGUAGES.map((language) => ({
    value: language,
    short: language.toUpperCase(),
    label: t(`language.${language}`),
  }));

  return (
    <AppShell
      brand={brand}
      headerEnd={
        <>
          <TenantSwitch />
          <NotificationBell />
          <LanguageSwitch
            label={t('language.label')}
            options={languageOptions}
            value={i18n.language as Language}
            onChange={(language) => void changeLanguage(language)}
          />
          <UserMenu
            label={t('user.menu')}
            name={userName}
            icon={<CircleUser size={ICON_SIZE} aria-hidden="true" />}
            {...(isLocalMode()
              ? {}
              : {
                  logout: {
                    label: t('auth.logout'),
                    icon: <LogOut size={16} aria-hidden="true" />,
                    onLogout: () => void auth.signoutRedirect(),
                  },
                })}
          >
            <NotificationSettings />
          </UserMenu>
        </>
      }
      navigationLabel={t('navigation.label')}
      groups={[
        {
          items: [
            {
              to: PATHS.quickInput,
              label: t('navigation.quickInput'),
              icon: <QuickInputIcon size={ICON_SIZE} aria-hidden="true" />,
            },
          ],
        },
        {
          title: t('navigation.areas'),
          items: AREAS.map(({ area, icon: Icon }) => ({
            to: PATHS[area],
            label: t(`navigation.${area}`),
            icon: <Icon size={ICON_SIZE} aria-hidden="true" />,
          })),
        },
      ]}
      collapsed={collapsed}
      onCollapsedChange={(value) => {
        writePreference(STORAGE_KEYS.navigationCollapsed, String(value));
        setCollapsed(value);
      }}
      labels={{
        open: t('navigation.open'),
        close: t('navigation.close'),
        collapse: t('navigation.collapse'),
        expand: t('navigation.expand'),
      }}
      icons={{
        open: <Menu size={ICON_SIZE} aria-hidden="true" />,
        collapse: <PanelLeftClose size={ICON_SIZE} aria-hidden="true" />,
        expand: <PanelLeftOpen size={ICON_SIZE} aria-hidden="true" />,
      }}
    >
      <Outlet />
    </AppShell>
  );
}
