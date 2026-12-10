import { observer } from 'mobx-react-lite';
import { useState, type SubmitEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { TenantListItemDto } from '../api';
import { useStores } from '../stores';
import { openTenant } from '../tenants';
import { ConfirmDeleteButton } from './ConfirmDeleteButton';
import { SettingsTabs } from './SettingsTabs';

interface TenantRowProps {
  tenant: TenantListItemDto;
  deletable: boolean;
}

const TenantRow = observer(function TenantRow({ tenant, deletable }: TenantRowProps) {
  const { t } = useTranslation();
  const { tenantStore, tenantId } = useStores();
  const [name, setName] = useState(tenant.name);
  const current = tenant.id === tenantId;
  const unchanged = name.trim() === '' || name.trim() === tenant.name;

  const rename = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    void tenantStore.rename(tenant.id, name.trim());
  };

  const remove = async () => {
    if (await tenantStore.remove(tenant.id)) {
      const next = tenantStore.tenants.find((other) => other.id !== tenant.id);
      if (current && next !== undefined) {
        openTenant(next.id);
      }
    }
  };

  return (
    <li className="box">
      <form className="field has-addons" onSubmit={rename}>
        <div className="control is-expanded">
          <input
            className="input"
            aria-label={t('tenants.nameLabel')}
            value={name}
            maxLength={100}
            onChange={(event) => {
              setName(event.target.value);
            }}
          />
        </div>
        <div className="control">
          <button type="submit" className="button" disabled={unchanged || tenantStore.managing}>
            {t('tenants.rename')}
          </button>
        </div>
      </form>
      <div className="buttons">
        {current ? (
          <span className="tag">{t('tenants.current')}</span>
        ) : (
          <button
            type="button"
            className="button"
            onClick={() => {
              openTenant(tenant.id);
            }}
          >
            {t('tenants.open')}
          </button>
        )}
        {deletable && <ConfirmDeleteButton busy={tenantStore.managing} onConfirm={() => void remove()} />}
      </div>
    </li>
  );
});

/** The management of the tenants in the local edition: create, rename and delete; the last tenant stays. */
export const TenantsPage = observer(function TenantsPage() {
  const { t } = useTranslation();
  const { tenantStore } = useStores();
  const [name, setName] = useState('');
  const [missing, setMissing] = useState(false);
  const deletable = tenantStore.tenants.length > 1;

  const create = async (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmed = name.trim();
    setMissing(trimmed === '');
    if (trimmed !== '' && (await tenantStore.create(trimmed))) {
      setName('');
    }
  };

  return (
    <section className="page">
      <SettingsTabs />
      <section aria-label={t('tenants.listLabel')}>
        <p className="has-text-grey">{t('tenants.intro')}</p>
        <p className="help">{deletable ? t('tenants.deleteHint') : t('tenants.lastHint')}</p>
        {tenantStore.manageError !== undefined && (
          <p className="notification is-danger is-light" role="alert">
            {tenantStore.manageError === 'last' ? t('tenants.errorLast') : t('tenants.errorFailed')}
          </p>
        )}
        <ul>
          {tenantStore.tenants.map((tenant) => (
            <TenantRow key={`${tenant.id}-${tenant.name}`} tenant={tenant} deletable={deletable} />
          ))}
        </ul>
      </section>
      <form className="box" aria-label={t('tenants.newLabel')} onSubmit={(event) => void create(event)}>
        <div className="field">
          <label className="label" htmlFor="new-tenant-name">
            {t('tenants.newLabel')}
          </label>
          <div className="control">
            <input
              id="new-tenant-name"
              className={missing ? 'input is-danger' : 'input'}
              value={name}
              maxLength={100}
              onChange={(event) => {
                setName(event.target.value);
              }}
            />
          </div>
          {missing && <p className="help is-danger">{t('tenants.nameMissing')}</p>}
        </div>
        <button type="submit" className="button is-primary" disabled={tenantStore.managing}>
          {t('tenants.create')}
        </button>
      </form>
    </section>
  );
});
