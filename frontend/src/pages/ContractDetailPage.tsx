import { ChevronLeft, RotateCcw, SquareX } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useParams } from 'react-router';

import type { ContractDto } from '../api';
import { CONTRACTS_PATH, ID_PARAMETER, invoicePath, NEW_INVOICE_PATH } from '../navigation';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';
import { ConfirmDeleteButton } from './ConfirmDeleteButton';
import { ContractForm } from './ContractForm';
import { DocumentCard } from './DocumentCard';
import { FinanceLoadMessage, FinanceSaveNotices } from './FinanceNotices';
import { formatDate, formatMoney, todayIso } from './financeFormat';

const ICON_SIZE = 16;

export const ContractDetailPage = observer(function ContractDetailPage() {
  const { t } = useTranslation();
  const { contractStore: store } = useStores();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    void store.load(id);
  }, [store, id]);

  const contract = store.id === id ? store.contract : null;

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={CONTRACTS_PATH}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('contracts.back')}</span>
      </Link>
      {contract === null ? (
        <FinanceLoadMessage state={store.loadState} onRetry={() => void store.reload()} />
      ) : (
        // A new version (saved, terminated or reloaded) resets the form to the stored state.
        <ContractDetail key={contract.audit.version} contract={contract} />
      )}
    </section>
  );
});

const ContractDetail = observer(function ContractDetail({ contract }: { contract: ContractDto }) {
  const { t, i18n } = useTranslation();
  const { contractStore: store } = useStores();
  const navigate = useNavigate();
  const { data, audit } = contract;

  const remove = async () => {
    if (await store.remove()) {
      void navigate(CONTRACTS_PATH);
    }
  };

  return (
    <>
      <div className="element-heading">
        <h1 className="title">{data.title}</h1>
      </div>
      <p className="element-meta-line is-size-7 has-text-grey">
        <span className="tag is-rounded">{t(`contracts.status.${data.status}`)}</span>
        <span>
          {t('taskDetail.version', { version: audit.version })} · {t('taskDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
      </p>
      <FinanceSaveNotices error={store.saveError} onReload={() => void store.reload()} />
      <ContractStatusBox contract={contract} />
      <ContractForm contract={data} saving={store.saving} onSubmit={(content) => void store.save(content)} />
      <ContractInvoices contractId={contract.id} />
      <DocumentCard ownerType="CONTRACT" ownerId={contract.id} />
      <div className="buttons is-right">
        <ConfirmDeleteButton busy={store.saving} onConfirm={() => void remove()} />
      </div>
    </>
  );
});

const ContractStatusBox = observer(function ContractStatusBox({ contract }: { contract: ContractDto }) {
  const { t, i18n } = useTranslation();
  const { contractStore: store } = useStores();
  const { data } = contract;
  const [terminating, setTerminating] = useState(false);
  const [endDate, setEndDate] = useState(todayIso());

  return (
    <section className="box" aria-labelledby="contract-status-title">
      <h2 id="contract-status-title" className="title is-6">
        {t('contracts.statusTitle')}
      </h2>
      <p>
        {data.nextCancellationDate === undefined
          ? t('contracts.noCancellationDate')
          : t('contracts.cancelBy', { date: formatDate(data.nextCancellationDate, i18n.language) })}
        {data.endDate !== undefined && ` · ${t('contracts.endsOn', { date: formatDate(data.endDate, i18n.language) })}`}
      </p>
      {data.costAmount !== undefined && (
        <p className="is-size-7 has-text-grey">{formatMoney(data.costAmount, data.costCurrency, i18n.language)}</p>
      )}
      <div className="finance-actions">
        {data.status === 'ACTIVE' && !terminating && (
          <button
            type="button"
            className="button is-warning is-outlined"
            onClick={() => {
              setTerminating(true);
            }}
          >
            <SquareX size={ICON_SIZE} aria-hidden="true" />
            <span>{t('contracts.terminate')}</span>
          </button>
        )}
        {data.status === 'ACTIVE' && terminating && (
          <>
            <label className="label" htmlFor="contract-end-date">
              {t('contracts.endDateLabel')}
            </label>
            <input
              id="contract-end-date"
              className="input"
              type="date"
              value={endDate}
              onChange={(event) => {
                setEndDate(event.target.value);
              }}
            />
            <button
              type="button"
              className={store.saving ? 'button is-warning is-loading' : 'button is-warning'}
              disabled={endDate === ''}
              onClick={() => void store.terminate(endDate)}
            >
              {t('contracts.terminateConfirm')}
            </button>
            <button
              type="button"
              className="button"
              onClick={() => {
                setTerminating(false);
              }}
            >
              {t('contracts.terminateCancel')}
            </button>
          </>
        )}
        {data.status !== 'ACTIVE' && (
          <button
            type="button"
            className={store.saving ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined'}
            onClick={() => void store.reactivate()}
          >
            <RotateCcw size={ICON_SIZE} aria-hidden="true" />
            <span>{t('contracts.reactivate')}</span>
          </button>
        )}
      </div>
    </section>
  );
});

const ContractInvoices = observer(function ContractInvoices({ contractId }: { contractId: string }) {
  const { t, i18n } = useTranslation();
  const { invoiceListStore: store } = useStores();

  useEffect(() => {
    void store.load();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  const invoices = store.items.filter((invoice) => invoice.data.contractId === contractId);

  return (
    <section className="box" aria-labelledby="contract-invoices-title">
      <div className="element-heading">
        <h2 id="contract-invoices-title" className="title is-6">
          {t('contracts.invoices')}
        </h2>
        <Link className="button is-small" to={`${NEW_INVOICE_PATH}?contract=${encodeURIComponent(contractId)}`}>
          {t('contracts.newInvoice')}
        </Link>
      </div>
      {invoices.length === 0 ? (
        <p className="has-text-grey">{t('contracts.noInvoices')}</p>
      ) : (
        <ul>
          {invoices.map((invoice) => (
            <li key={invoice.id}>
              <Link to={invoicePath(invoice.id)}>
                {invoice.data.invoiceNumber ?? invoice.data.sender}
                {invoice.data.amount !== undefined &&
                  ` · ${formatMoney(invoice.data.amount, invoice.data.currency, i18n.language)}`}{' '}
                · {t(`invoices.status.${invoice.data.status}`)}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
});
