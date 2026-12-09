import { Ban, Check, ChevronLeft, RotateCcw } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useParams } from 'react-router';

import type { InvoiceDto } from '../api';
import { contractPath, ID_PARAMETER, INVOICES_PATH } from '../navigation';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';
import { ConfirmDeleteButton } from './ConfirmDeleteButton';
import { DocumentCard } from './DocumentCard';
import { FinanceLoadMessage, FinanceSaveNotices } from './FinanceNotices';
import { formatDate } from './financeFormat';
import { InvoiceForm } from './InvoiceForm';

const ICON_SIZE = 16;

export const InvoiceDetailPage = observer(function InvoiceDetailPage() {
  const { t } = useTranslation();
  const { invoiceStore: store } = useStores();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    void store.load(id);
  }, [store, id]);

  const invoice = store.id === id ? store.invoice : null;

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={INVOICES_PATH}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('invoices.back')}</span>
      </Link>
      {invoice === null ? (
        <FinanceLoadMessage state={store.loadState} onRetry={() => void store.reload()} />
      ) : (
        // A new version (saved, paid or reloaded) resets the form to the stored state.
        <InvoiceDetail key={invoice.audit.version} invoice={invoice} />
      )}
    </section>
  );
});

const InvoiceDetail = observer(function InvoiceDetail({ invoice }: { invoice: InvoiceDto }) {
  const { t, i18n } = useTranslation();
  const { invoiceStore: store, contractListStore } = useStores();
  const navigate = useNavigate();
  const { data, audit } = invoice;
  const open = data.status === 'OPEN';

  // The form offers the contracts.
  useEffect(() => {
    void contractListStore.load();
  }, [contractListStore]);

  const remove = async () => {
    if (await store.remove()) {
      void navigate(INVOICES_PATH);
    }
  };

  return (
    <>
      <div className="element-heading">
        <h1 className="title">{data.sender}</h1>
        <div className="finance-actions">
          {open && (
            <button
              type="button"
              className={store.saving ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined'}
              onClick={() => void store.pay()}
            >
              <Check size={ICON_SIZE} aria-hidden="true" />
              <span>{t('invoices.pay')}</span>
            </button>
          )}
          {open && (
            <button type="button" className="button is-warning is-outlined" onClick={() => void store.cancel()}>
              <Ban size={ICON_SIZE} aria-hidden="true" />
              <span>{t('invoices.cancel')}</span>
            </button>
          )}
          {!open && (
            <button type="button" className="button is-outlined" onClick={() => void store.reopen()}>
              <RotateCcw size={ICON_SIZE} aria-hidden="true" />
              <span>{t('invoices.reopen')}</span>
            </button>
          )}
        </div>
      </div>
      <p className="element-meta-line is-size-7 has-text-grey">
        <span className="tag is-rounded">{t(`invoices.status.${data.status}`)}</span>
        {data.paidDate !== undefined && (
          <span>{t('invoices.paidOn', { date: formatDate(data.paidDate, i18n.language) })}</span>
        )}
        <span>
          {t('taskDetail.version', { version: audit.version })} · {t('taskDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
        {data.contractId !== undefined && <Link to={contractPath(data.contractId)}>{t('invoices.toContract')}</Link>}
      </p>
      <FinanceSaveNotices error={store.saveError} onReload={() => void store.reload()} />
      <InvoiceForm invoice={data} saving={store.saving} onSubmit={(content) => void store.save(content)} />
      <DocumentCard ownerType="INVOICE" ownerId={invoice.id} />
      <div className="buttons is-right">
        <ConfirmDeleteButton busy={store.saving} onConfirm={() => void remove()} />
      </div>
    </>
  );
});
