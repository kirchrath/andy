import { Check, ChevronRight, Clock } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { InvoiceListItemDto } from '../api';
import { invoicePath } from '../navigation';
import { ALL_INVOICES, formatAmount, useStores, type InvoiceFilter } from '../stores';
import { SegmentedControl } from '../ui';
import { formatDueDate, isOverdue } from './taskDates';
import { LifeAreaIcon } from './LifeArea';
import { ProjectFilter } from './ProjectFilter';
import { ProjectTag } from './ProjectTag';
import { TagFilter } from './TagFilter';
import { TagMarks } from './TagMarks';

const ICON_SIZE = 14;
const CHEVRON_SIZE = 18;
const FILTERS: readonly InvoiceFilter[] = ['OPEN', 'PAID', 'CANCELLED', ALL_INVOICES];

/** The list of invoices, the content of the tab "Rechnungen" of the finance page. */
export const InvoiceList = observer(function InvoiceList() {
  const { t } = useTranslation();
  const { invoiceListStore: store } = useStores();

  useEffect(() => {
    void store.loadInitial();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <>
      <p className="subtitle is-6 has-text-grey">{t('invoices.lead')}</p>
      <div className="invoice-list-toolbar">
        <SegmentedControl
          label={t('invoices.filterLabel')}
          options={FILTERS.map((filter) => ({ value: filter, label: t(`invoices.filter.${filter}`) }))}
          value={store.filter}
          onChange={(filter) => void store.changeFilter(filter)}
        />
        <ProjectFilter value={store.project} onChange={(project) => void store.changeProject(project)} />
        <TagFilter kind="invoices" value={store.tag} onChange={(tag) => void store.changeTag(tag)} />
        <span className="is-size-7 has-text-grey">
          {t(`invoices.count.${store.filter}`, { count: store.totalCount })}
        </span>
      </div>
      <section className="box invoice-list" aria-label={t('finance.invoices')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('invoices.liveInterrupted')}
          </p>
        )}
        {store.actionError && (
          <p className="notification is-danger is-light" role="alert">
            {t('invoices.actionFailed')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('invoices.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.refresh()}>
              {t('invoices.retry')}
            </button>
          </div>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t(`invoices.empty.${store.filter}`)}</p>
        )}
        <ul className="invoices">
          {store.items.map((item) => (
            <InvoiceListEntry key={item.id} item={item} />
          ))}
        </ul>
        {store.hasMore && (
          <button
            type="button"
            className={store.loading ? 'button is-fullwidth is-loading' : 'button is-fullwidth'}
            onClick={() => void store.loadMore()}
          >
            {t('invoices.loadMore')}
          </button>
        )}
      </section>
    </>
  );
});

const InvoiceListEntry = observer(function InvoiceListEntry({ item }: { item: InvoiceListItemDto }) {
  const { t, i18n } = useTranslation();
  const { invoiceListStore: store } = useStores();
  const done = item.status === 'PAID';
  const cancelled = item.status === 'CANCELLED';
  const now = new Date();
  const overdue = !done && !cancelled && item.dueDate !== undefined && isOverdue(item.dueDate, now);
  const due =
    item.dueDate === undefined
      ? t('invoices.noDue')
      : t(overdue ? 'invoices.overdue' : 'invoices.due', { date: formatDueDate(item.dueDate, i18n.language, now) });

  return (
    <li className={done || cancelled ? 'invoice is-done' : 'invoice'}>
      <button
        type="button"
        className={store.isPending(item.id) ? 'invoice-check is-loading' : 'invoice-check'}
        role="checkbox"
        aria-checked={done}
        aria-label={t(done ? 'invoices.reopen' : 'invoices.pay', { issuer: item.issuer })}
        disabled={store.isPending(item.id) || cancelled}
        onClick={() => void store.toggle(item)}
      >
        {done && <Check size={ICON_SIZE} aria-hidden="true" />}
      </button>
      <Link className="invoice-link" to={invoicePath(item.id)}>
        <span className="invoice-body">
          <span className="invoice-title">{item.issuer}</span>
          <span className={overdue ? 'invoice-due is-overdue' : 'invoice-due has-text-grey'}>
            <LifeAreaIcon area={item.area} />
            {item.invoiceNumber !== undefined && <span>{item.invoiceNumber} ·</span>}
            <Clock size={ICON_SIZE} aria-hidden="true" />
            <span>{due}</span>
            {item.edited && <span className="has-text-grey has-text-weight-normal">· {t('invoices.edited')}</span>}
            <ProjectTag projectId={item.projectId} />
            <TagMarks tags={item.tags} />
          </span>
        </span>
        <span className="tag is-rounded">{formatAmount(item.amount, item.currency)}</span>
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
    </li>
  );
});
