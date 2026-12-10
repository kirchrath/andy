import { LoaderCircle } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';

import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import type { TenantStore } from '../stores';
import { StatusScreen } from '../ui';
import { tenantBasename, tenantIdFromPath } from './tenantPath';

const ICON_SIZE = 32;

interface TenantGateProps {
  tenantStore: TenantStore;
  /** The app of one tenant. */
  children: (tenantId: string) => ReactNode;
  /** Changes the address; only tests replace it. */
  redirect?: (url: string) => void;
}

function replaceLocation(url: string): void {
  window.location.replace(url);
}

/**
 * Loads the tenants of the user and starts the app for the tenant in the address. Without a (known) tenant the user is
 * sent to the tenant used last on this device, else to the first one; a path without tenant (an old link) is kept.
 */
export const TenantGate = observer(function TenantGate({
  tenantStore,
  children,
  redirect = replaceLocation,
}: TenantGateProps) {
  const { t } = useTranslation();
  const { loadState, tenants } = tenantStore;
  const { pathname, search, hash } = window.location;
  const pathTenant = tenantIdFromPath(pathname);
  const current = pathTenant === null ? undefined : tenantStore.find(pathTenant);
  const remembered = readPreference(STORAGE_KEYS.lastTenant);
  const fallback = (tenantStore.find(remembered ?? '') ?? tenants[0])?.id;
  const mustRedirect = loadState === 'loaded' && current === undefined && fallback !== undefined;

  useEffect(() => {
    void tenantStore.load();
  }, [tenantStore]);

  useEffect(() => {
    if (current !== undefined) {
      writePreference(STORAGE_KEYS.lastTenant, current.id);
    }
  }, [current]);

  useEffect(() => {
    if (mustRedirect) {
      const rest = pathTenant === null ? `${pathname}${search}${hash}` : '/';
      redirect(`${tenantBasename(fallback)}${rest}`);
    }
  }, [mustRedirect, fallback, pathTenant, pathname, search, hash, redirect]);

  if (loadState === 'failed') {
    return (
      <StatusScreen
        title={t('tenant.errorTitle')}
        text={t('tenant.errorText')}
        action={{ label: t('tenant.retry'), onClick: () => void tenantStore.load() }}
      />
    );
  }
  if (loadState === 'loaded' && fallback === undefined) {
    return <StatusScreen title={t('tenant.noneTitle')} text={t('tenant.noneText')} />;
  }
  if (current === undefined) {
    return (
      <StatusScreen title={t('tenant.loading')}>
        <LoaderCircle className="status-spinner" size={ICON_SIZE} aria-hidden="true" />
      </StatusScreen>
    );
  }
  return children(current.id);
});
