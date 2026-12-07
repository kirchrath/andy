import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { formatDateTime } from '../format';
import { PATHS, tenantPath } from '../paths';
import { useStores } from '../stores';
import { LoadFailed } from './LoadFailed';
import { TenantStatusTag } from './TenantStatusTag';

export const TenantListPage = observer(function TenantListPage() {
  const { t, i18n } = useTranslation();
  const { tenantListStore: store } = useStores();

  useEffect(() => {
    void store.load(0);
  }, [store]);

  return (
    <section>
      <div className="page-header">
        <h1 className="title is-4 mb-0">{t('tenants.title')}</h1>
        <Link to={PATHS.newTenant} className="button is-primary">
          {t('tenants.create')}
        </Link>
      </div>
      {store.loadState === 'failed' && <LoadFailed onRetry={() => void store.load()} />}
      {store.loadState === 'loaded' && store.items.length === 0 && (
        <p className="has-text-grey">{t('tenants.empty')}</p>
      )}
      {store.items.length > 0 && (
        <table className="table is-fullwidth is-hoverable">
          <thead>
            <tr>
              <th>{t('tenant.name')}</th>
              <th>{t('tenant.ownerEmail')}</th>
              <th>{t('tenant.status')}</th>
              <th>{t('tenant.deleteAfter')}</th>
            </tr>
          </thead>
          <tbody>
            {store.items.map((tenant) => (
              <tr key={tenant.id}>
                <td>
                  <Link to={tenantPath(tenant.id)}>{tenant.name}</Link>
                </td>
                <td>{tenant.ownerEmail}</td>
                <td>
                  <TenantStatusTag status={tenant.status} />
                </td>
                <td>{tenant.deleteAfter === undefined ? '' : formatDateTime(tenant.deleteAfter, i18n.language)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {store.totalPages > 1 && (
        <nav className="pagination-bar" aria-label={t('tenants.pages')}>
          <button
            type="button"
            className="button is-small"
            disabled={!store.hasPrevious}
            onClick={() => void store.load(store.page - 1)}
          >
            {t('tenants.previous')}
          </button>
          <span className="is-size-7 has-text-grey">
            {t('tenants.page', { page: store.page + 1, pages: store.totalPages, count: store.totalCount })}
          </span>
          <button
            type="button"
            className="button is-small"
            disabled={!store.hasNext}
            onClick={() => void store.load(store.page + 1)}
          >
            {t('tenants.next')}
          </button>
        </nav>
      )}
    </section>
  );
});
