import { Ban, Check, ChevronLeft, RotateCcw } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import type { InvoiceDto } from '../api';
import { PATHS, ID_PARAMETER } from '../navigation';
import { formatAmount, useStores } from '../stores';
import { RelativeTime } from '../ui';
import { formatDateTime, fromDueDateInput, toDueDateInput } from './taskDates';
import { ElementOrigin } from './ElementOrigin';
import { LifeAreaDetail } from './LifeArea';
import { ProjectOrigin } from './ProjectTag';
import { ProjectSelect } from './ProjectSelect';
import { TagEditor } from './TagEditor';

export const MAX_ISSUER_LENGTH = 500;
export const MAX_NUMBER_LENGTH = 200;
export const CURRENCY_LENGTH = 3;
const MAX_DESCRIPTION_LENGTH = 10_000;
const ICON_SIZE = 16;
const IDS = {
  issuer: 'invoice-issuer',
  issuerHelp: 'invoice-issuer-help',
  number: 'invoice-number',
  amount: 'invoice-amount',
  amountHelp: 'invoice-amount-help',
  currency: 'invoice-currency',
  description: 'invoice-description',
  dueDate: 'invoice-due-date',
  dueTime: 'invoice-due-time',
} as const;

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
      <Link className="invoice-back has-text-grey" to={PATHS.finance}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('invoiceDetail.back')}</span>
      </Link>
      {invoice === null ? (
        <InvoiceLoadMessage />
      ) : (
        // A new version (saved, paid, cancelled or reloaded) resets the form to the stored state.
        <InvoiceDetail key={invoice.audit.version} invoice={invoice} />
      )}
    </section>
  );
});

const InvoiceLoadMessage = observer(function InvoiceLoadMessage() {
  const { t } = useTranslation();
  const { invoiceStore: store } = useStores();

  if (store.loadState === 'notFound') {
    return (
      <div className="box">
        <h1 className="title is-4">{t('invoiceDetail.notFound')}</h1>
        <p className="has-text-grey">{t('invoiceDetail.notFoundText')}</p>
      </div>
    );
  }
  if (store.loadState === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('invoiceDetail.loadError')}</p>
        <button type="button" className="button is-small" onClick={() => void store.reload()}>
          {t('invoiceDetail.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('invoiceDetail.formLabel')} />;
});

const InvoiceDetail = observer(function InvoiceDetail({ invoice }: { invoice: InvoiceDto }) {
  const { t, i18n } = useTranslation();
  const { invoiceStore: store } = useStores();
  const { data, audit } = invoice;
  const open = data.status === 'OPEN';

  return (
    <>
      <div className="invoice-heading">
        <h1 className="title">
          {data.issuer} · {formatAmount(data.amount, data.currency)}
        </h1>
        <div className="buttons">
          {open ? (
            <>
              <button
                type="button"
                className={
                  store.statusChanging ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined'
                }
                onClick={() => void store.pay()}
              >
                <Check size={ICON_SIZE} aria-hidden="true" />
                <span>{t('invoiceDetail.pay')}</span>
              </button>
              <button type="button" className="button is-outlined" onClick={() => void store.cancel()}>
                <Ban size={ICON_SIZE} aria-hidden="true" />
                <span>{t('invoiceDetail.cancel')}</span>
              </button>
            </>
          ) : (
            <button
              type="button"
              className={
                store.statusChanging ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined'
              }
              onClick={() => void store.reopen()}
            >
              <RotateCcw size={ICON_SIZE} aria-hidden="true" />
              <span>{t('invoiceDetail.reopen')}</span>
            </button>
          )}
        </div>
      </div>
      <p className="invoice-meta is-size-7 has-text-grey">
        <span className={data.status === 'PAID' ? 'tag is-rounded is-success is-light' : 'tag is-rounded'}>
          {t(`invoices.status.${data.status}`)}
        </span>
        <span>
          {t('invoiceDetail.version', { version: audit.version })} · {t('invoiceDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
      </p>
      {store.statusError && (
        <p className="notification is-danger is-light" role="alert">
          {t('invoiceDetail.statusFailed')}
        </p>
      )}
      {store.saveError === 'conflict' && (
        <div className="notification is-link is-light invoice-conflict" role="alert">
          <div>
            <p className="has-text-weight-semibold">{t('invoiceDetail.conflict')}</p>
            <p className="is-size-7">{t('invoiceDetail.conflictText')}</p>
          </div>
          <button type="button" className="button is-small is-link is-outlined" onClick={() => void store.reload()}>
            {t('invoiceDetail.reload')}
          </button>
        </div>
      )}
      <InvoiceForm invoice={invoice} />
      <section className="box" aria-labelledby="invoice-origin-title">
        <h2 id="invoice-origin-title" className="title is-6">
          {t('invoiceDetail.origin')}
        </h2>
        <ElementOrigin origin={data.origin} />
        <LifeAreaDetail area={data.area} />
        <ProjectOrigin projectId={data.projectId} />
        <p className="is-size-7 has-text-grey">
          {t(data.edited ? 'invoiceDetail.editedHint' : 'invoiceDetail.uneditedHint')}
        </p>
        <p className="is-size-7 has-text-grey">
          {t('invoiceDetail.created', { date: formatDateTime(audit.createdDate, i18n.language) })} ·{' '}
          {t('invoiceDetail.modified', { date: formatDateTime(audit.lastModifiedDate, i18n.language) })}
          {data.paidDate !== undefined &&
            ` · ${t('invoiceDetail.paid', { date: formatDateTime(data.paidDate, i18n.language) })}`}
        </p>
      </section>
    </>
  );
});

const InvoiceForm = observer(function InvoiceForm({ invoice }: { invoice: InvoiceDto }) {
  const { t } = useTranslation();
  const { invoiceStore: store } = useStores();
  const initialDue = toDueDateInput(invoice.data.dueDate);
  const initialDescription = invoice.data.description ?? '';
  const [issuer, setIssuer] = useState(invoice.data.issuer);
  const [invoiceNumber, setInvoiceNumber] = useState(invoice.data.invoiceNumber ?? '');
  const [amount, setAmount] = useState(String(invoice.data.amount));
  const [currency, setCurrency] = useState(invoice.data.currency);
  const [description, setDescription] = useState(initialDescription);
  const [dueDate, setDueDate] = useState(initialDue.date);
  const [dueTime, setDueTime] = useState(initialDue.time);
  const [projectId, setProjectId] = useState(invoice.data.projectId);
  const [tags, setTags] = useState<string[]>(invoice.data.tags);
  const [issuerMissing, setIssuerMissing] = useState(false);
  const [amountInvalid, setAmountInvalid] = useState(false);

  const discard = () => {
    setIssuer(invoice.data.issuer);
    setInvoiceNumber(invoice.data.invoiceNumber ?? '');
    setAmount(String(invoice.data.amount));
    setCurrency(invoice.data.currency);
    setDescription(initialDescription);
    setDueDate(initialDue.date);
    setDueTime(initialDue.time);
    setProjectId(invoice.data.projectId);
    setTags(invoice.data.tags);
    setIssuerMissing(false);
    setAmountInvalid(false);
  };

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedIssuer = issuer.trim();
    const parsedAmount = Number(amount.replace(',', '.'));
    const trimmedCurrency = currency.trim().toUpperCase();
    const missing = trimmedIssuer === '';
    const invalid =
      amount.trim() === '' ||
      !Number.isFinite(parsedAmount) ||
      parsedAmount < 0 ||
      trimmedCurrency.length !== CURRENCY_LENGTH;
    setIssuerMissing(missing);
    setAmountInvalid(invalid);
    if (missing || invalid) {
      return;
    }
    const trimmedNumber = invoiceNumber.trim();
    const trimmedDescription = description.trim();
    const due = fromDueDateInput({ date: dueDate, time: dueTime });
    await store.save({
      issuer: trimmedIssuer,
      amount: parsedAmount,
      currency: trimmedCurrency,
      ...(trimmedNumber === '' ? {} : { invoiceNumber: trimmedNumber }),
      ...(trimmedDescription === '' ? {} : { description: trimmedDescription }),
      ...(due === undefined ? {} : { dueDate: due }),
      ...(projectId === undefined ? {} : { projectId }),
      tags,
    });
  };

  const issuerError = issuerMissing ? t('invoiceDetail.issuerMissing') : null;
  const amountError = amountInvalid ? t('invoiceDetail.amountInvalid') : null;

  return (
    <form
      className="box invoice-form"
      aria-label={t('invoiceDetail.formLabel')}
      noValidate
      onSubmit={(event) => void save(event)}
    >
      <div className="field">
        <label className="label" htmlFor={IDS.issuer}>
          {t('invoiceDetail.issuerLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.issuer}
            className={issuerError === null ? 'input' : 'input is-danger'}
            value={issuer}
            maxLength={MAX_ISSUER_LENGTH}
            aria-invalid={issuerError !== null}
            aria-describedby={IDS.issuerHelp}
            onChange={(event) => {
              setIssuer(event.target.value);
              setIssuerMissing(false);
            }}
          />
        </div>
        {issuerError !== null && (
          <p id={IDS.issuerHelp} className="help is-danger">
            {issuerError}
          </p>
        )}
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.number}>
          {t('invoiceDetail.numberLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.number}
            className="input"
            value={invoiceNumber}
            maxLength={MAX_NUMBER_LENGTH}
            onChange={(event) => {
              setInvoiceNumber(event.target.value);
            }}
          />
        </div>
      </div>
      <div className="columns is-mobile is-multiline">
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.amount}>
            {t('invoiceDetail.amountLabel')}
          </label>
          <input
            id={IDS.amount}
            className={amountError === null ? 'input' : 'input is-danger'}
            inputMode="decimal"
            value={amount}
            aria-invalid={amountError !== null}
            aria-describedby={IDS.amountHelp}
            onChange={(event) => {
              setAmount(event.target.value);
              setAmountInvalid(false);
            }}
          />
        </div>
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.currency}>
            {t('invoiceDetail.currencyLabel')}
          </label>
          <input
            id={IDS.currency}
            className={amountError === null ? 'input' : 'input is-danger'}
            value={currency}
            maxLength={CURRENCY_LENGTH}
            onChange={(event) => {
              setCurrency(event.target.value.toUpperCase());
              setAmountInvalid(false);
            }}
          />
        </div>
      </div>
      {amountError !== null && (
        <p id={IDS.amountHelp} className="help is-danger">
          {amountError}
        </p>
      )}
      <div className="field">
        <label className="label" htmlFor={IDS.description}>
          {t('invoiceDetail.descriptionLabel')}
        </label>
        <div className="control">
          <textarea
            id={IDS.description}
            className="textarea"
            rows={3}
            value={description}
            maxLength={MAX_DESCRIPTION_LENGTH}
            onChange={(event) => {
              setDescription(event.target.value);
            }}
          />
        </div>
      </div>
      <div className="columns is-mobile is-multiline invoice-due">
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.dueDate}>
            {t('invoiceDetail.dueDateLabel')}
          </label>
          <input
            id={IDS.dueDate}
            className="input"
            type="date"
            value={dueDate}
            onChange={(event) => {
              setDueDate(event.target.value);
              if (event.target.value === '') {
                setDueTime('');
              }
            }}
          />
        </div>
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.dueTime}>
            {t('invoiceDetail.dueTimeLabel')}
          </label>
          <input
            id={IDS.dueTime}
            className="input"
            type="time"
            value={dueTime}
            disabled={dueDate === ''}
            onChange={(event) => {
              setDueTime(event.target.value);
            }}
          />
        </div>
      </div>
      <ProjectSelect
        id="invoice-project"
        label={t('projects.fieldLabel')}
        area={invoice.data.area}
        value={projectId}
        onChange={setProjectId}
        help={t('projects.editHint')}
      />
      <TagEditor id="invoice-tags" kind="invoices" area={invoice.data.area} value={tags} onChange={setTags} />
      {store.saveError === 'invalid' && (
        <p className="notification is-danger is-light" role="alert">
          {t('invoiceDetail.invalid')}
        </p>
      )}
      {store.saveError === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('invoiceDetail.saveFailed')}
        </p>
      )}
      <div className="buttons is-right">
        <button type="button" className="button" onClick={discard}>
          {t('invoiceDetail.discard')}
        </button>
        <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('invoiceDetail.save')}
        </button>
      </div>
    </form>
  );
});
