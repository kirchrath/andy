import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import type { TenantDto } from '../api';
import { formatBytes, formatDateTime } from '../format';
import { PATHS } from '../paths';
import { actionsFor, isEditable, useStores, type TenantAction } from '../stores';
import { FileSizeField } from './FileSizeField';
import { OllamaField } from './OllamaField';
import { LoadFailed } from './LoadFailed';
import { SaveErrorMessage } from './SaveErrorMessage';
import { TenantStatusTag } from './TenantStatusTag';

/** Actions that cannot be undone ask before they run. */
const CONFIRMED = ['request-deletion', 'delete-now'] as const;
type ConfirmedAction = (typeof CONFIRMED)[number];

function isConfirmed(action: TenantAction): action is ConfirmedAction {
  return (CONFIRMED as readonly TenantAction[]).includes(action);
}

export const TenantDetailPage = observer(function TenantDetailPage() {
  const { t } = useTranslation();
  const { id = '' } = useParams();
  const { tenantStore: store } = useStores();

  useEffect(() => {
    void store.load(id);
  }, [store, id]);

  const { tenant } = store;
  return (
    <section>
      <Link to={PATHS.tenants} className="is-size-7">
        {t('tenants.back')}
      </Link>
      {store.loadState === 'notFound' && <p className="has-text-grey mt-4">{t('tenant.notFound')}</p>}
      {store.loadState === 'failed' && <LoadFailed onRetry={() => void store.reload()} />}
      {tenant !== null && <TenantDetails key={`${id}-${String(tenant.audit.version)}`} tenant={tenant} />}
    </section>
  );
});

const TenantDetails = observer(function TenantDetails({ tenant }: { tenant: TenantDto }) {
  const { t, i18n } = useTranslation();
  const { tenantStore: store } = useStores();
  const { data, audit } = tenant;

  const run = (action: TenantAction) => {
    if (isConfirmed(action) && !window.confirm(t(`action.confirm.${action}`, { name: data.name }))) {
      return;
    }
    void store.run(action);
  };

  return (
    <>
      <div className="page-header">
        <h1 className="title is-4 mb-0">{data.name}</h1>
        <TenantStatusTag status={data.status} />
      </div>
      <div className="columns">
        <div className="column">
          <dl className="details">
            <dt>{t('tenant.ownerEmail')}</dt>
            <dd>{data.ownerEmail}</dd>
            <dt>{t('tenant.maxFileSizeBytes')}</dt>
            <dd>{formatBytes(data.maxFileSizeBytes, i18n.language)}</dd>
            <dt>{t('tenant.ollama')}</dt>
            <dd>{t(data.ollamaAllowed ? 'common.yes' : 'common.no')}</dd>
            {data.deleteAfter !== undefined && (
              <>
                <dt>{t('tenant.deleteAfter')}</dt>
                <dd>{formatDateTime(data.deleteAfter, i18n.language)}</dd>
              </>
            )}
            <dt>{t('tenant.createdDate')}</dt>
            <dd>{formatDateTime(audit.createdDate, i18n.language)}</dd>
            <dt>{t('tenant.lastModifiedDate')}</dt>
            <dd>{formatDateTime(audit.lastModifiedDate, i18n.language)}</dd>
          </dl>
          <h2 className="title is-6">{t('action.title')}</h2>
          {store.actionError !== null && (
            <div className="notification is-danger is-light">{t(`action.error.${store.actionError}`)}</div>
          )}
          <div className="buttons">
            {actionsFor(data.status).map((action) => (
              <button
                key={action}
                type="button"
                className={isConfirmed(action) ? 'button is-danger is-outlined' : 'button'}
                disabled={store.runningAction !== null}
                onClick={() => {
                  run(action);
                }}
              >
                {t(`action.${action}`)}
              </button>
            ))}
            <button type="button" className="button is-text" onClick={() => void store.reload()}>
              {t('common.reload')}
            </button>
          </div>
        </div>
        <div className="column">
          {isEditable(data.status) ? (
            <TenantEditForm tenant={tenant} />
          ) : (
            data.note !== undefined && <p className="note">{data.note}</p>
          )}
        </div>
      </div>
    </>
  );
});

const TenantEditForm = observer(function TenantEditForm({ tenant }: { tenant: TenantDto }) {
  const { t } = useTranslation();
  const { tenantStore: store } = useStores();
  const [name, setName] = useState(tenant.data.name);
  const [maxFileSizeBytes, setMaxFileSizeBytes] = useState(String(tenant.data.maxFileSizeBytes));
  const [ollamaAllowed, setOllamaAllowed] = useState(tenant.data.ollamaAllowed);
  const [note, setNote] = useState(tenant.data.note ?? '');

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    void store.save({
      name: name.trim(),
      maxFileSizeBytes: Number(maxFileSizeBytes),
      ollamaAllowed,
      ...(note.trim() === '' ? {} : { note: note.trim() }),
    });
  };

  return (
    <form onSubmit={submit}>
      <h2 className="title is-6">{t('tenant.edit')}</h2>
      <SaveErrorMessage error={store.saveError} />
      {store.saveError === 'conflict' && (
        <button type="button" className="button is-small mb-3" onClick={() => void store.reload()}>
          {t('common.reload')}
        </button>
      )}
      <div className="field">
        <label className="label" htmlFor="name">
          {t('tenant.name')}
        </label>
        <div className="control">
          <input
            id="name"
            className="input"
            required
            maxLength={100}
            value={name}
            onChange={(event) => {
              setName(event.target.value);
            }}
          />
        </div>
      </div>
      <FileSizeField
        value={maxFileSizeBytes}
        onChange={setMaxFileSizeBytes}
        required
        emptyHelp={t('tenant.maxFileSizeRequired')}
      />
      <OllamaField checked={ollamaAllowed} onChange={setOllamaAllowed} />
      <div className="field">
        <label className="label" htmlFor="note">
          {t('tenant.note')}
        </label>
        <div className="control">
          <textarea
            id="note"
            className="textarea"
            maxLength={2000}
            value={note}
            onChange={(event) => {
              setNote(event.target.value);
            }}
          />
        </div>
      </div>
      <button type="submit" className="button is-primary" disabled={store.saving}>
        {t('common.save')}
      </button>
    </form>
  );
});
