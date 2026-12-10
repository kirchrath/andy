import { ChevronRight, Plus, Receipt } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { InvoiceDto, InvoiceStatusDto } from '../api';
import { invoicePath, NEW_INVOICE_PATH } from '../navigation';
import { useStores } from '../stores';
import { SegmentedControl } from '../ui';
import { FinanceTabs } from './FinanceTabs';
import { formatDate, formatMoney, todayIso } from './financeFormat';

const ICON_SIZE = 20;
const CHEVRON_SIZE = 18;
const ALL = 'ALL';
type InvoiceFilter = InvoiceStatusDto | typeof ALL;
const FILTERS: readonly InvoiceFilter[] = ['OPEN', 'PAID', 'CANCELLED', ALL];

export const InvoiceListPage = observer(function InvoiceListPage() {
  const { t } = useTranslation();
  const { invoiceListStore: store } = useStores();
  const [filter, setFilter] = useState<InvoiceFilter>('OPEN');

  useEffect(() => {
    void store.load();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  const items = store.items.filter((item) => filter === ALL || item.data.status === filter);

  return (
    <section className="page is-wide">
      <FinanceTabs />
      <div className="element-list-toolbar">
        <Link className="button is-primary" to={NEW_INVOICE_PATH}>
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('invoices.new')}</span>
        </Link>
        <SegmentedControl
          label={t('invoices.filterLabel')}
          options={FILTERS.map((value) => ({ value, label: t(`invoices.filter.${value}`) }))}
          value={filter}
          onChange={setFilter}
        />
        <span className="is-size-7 has-text-grey">{t('invoices.count', { count: items.length })}</span>
      </div>
      <section className="box element-list" aria-label={t('finance.invoices')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('finance.liveInterrupted')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('invoices.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.load()}>
              {t('finance.retry')}
            </button>
          </div>
        )}
        {items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t(`invoices.empty.${filter}`)}</p>
        )}
        <ul className="elements">
          {items.map((item) => (
            <InvoiceListEntry key={item.id} item={item} />
          ))}
        </ul>
      </section>
    </section>
  );
});

const InvoiceListEntry = observer(function InvoiceListEntry({ item }: { item: InvoiceDto }) {
  const { t, i18n } = useTranslation();
  const { data } = item;
  const overdue = data.status === 'OPEN' && data.dueDate !== undefined && data.dueDate < todayIso();

  return (
    <li className={data.status === 'OPEN' ? 'element' : 'element is-archived'}>
      <Link className="element-link" to={invoicePath(item.id)}>
        <Receipt className="has-text-grey" size={ICON_SIZE} aria-hidden="true" />
        <span className="element-body">
          <span className="element-title">{data.sender}</span>
          {data.invoiceNumber !== undefined && (
            <span className="element-summary has-text-grey">{data.invoiceNumber}</span>
          )}
          <span className="element-meta has-text-grey">
            <span className="tag is-rounded">{t(`invoices.status.${data.status}`)}</span>
            {data.amount !== undefined && <span>{formatMoney(data.amount, data.currency, i18n.language)}</span>}
            {data.dueDate !== undefined && (
              <span className={overdue ? 'has-text-danger' : undefined}>
                {t('invoices.dueOn', { date: formatDate(data.dueDate, i18n.language) })}
              </span>
            )}
          </span>
        </span>
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
    </li>
  );
});
