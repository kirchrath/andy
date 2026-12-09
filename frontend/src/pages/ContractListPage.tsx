import { ChevronRight, FileText, Plus } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { ContractDto } from '../api';
import { contractPath, NEW_CONTRACT_PATH } from '../navigation';
import { useStores } from '../stores';
import { FinanceTabs } from './FinanceTabs';
import { formatDate, formatMoney } from './financeFormat';

const ICON_SIZE = 20;
const CHEVRON_SIZE = 18;

export const ContractListPage = observer(function ContractListPage() {
  const { t } = useTranslation();
  const { contractListStore: store } = useStores();

  useEffect(() => {
    void store.load();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <section className="page is-wide">
      <FinanceTabs />
      <div className="element-list-toolbar">
        <Link className="button is-primary" to={NEW_CONTRACT_PATH}>
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('contracts.new')}</span>
        </Link>
        <span className="is-size-7 has-text-grey">{t('contracts.count', { count: store.items.length })}</span>
      </div>
      <section className="box element-list" aria-label={t('finance.contracts')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('finance.liveInterrupted')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('contracts.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.load()}>
              {t('finance.retry')}
            </button>
          </div>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t('contracts.empty')}</p>
        )}
        <ul className="elements">
          {store.items.map((item) => (
            <ContractListEntry key={item.id} item={item} />
          ))}
        </ul>
      </section>
    </section>
  );
});

const ContractListEntry = observer(function ContractListEntry({ item }: { item: ContractDto }) {
  const { t, i18n } = useTranslation();
  const { data } = item;
  const active = data.status === 'ACTIVE';

  return (
    <li className={active ? 'element' : 'element is-archived'}>
      <Link className="element-link" to={contractPath(item.id)}>
        <FileText className="has-text-grey" size={ICON_SIZE} aria-hidden="true" />
        <span className="element-body">
          <span className="element-title">{data.title}</span>
          {data.provider !== undefined && <span className="element-summary has-text-grey">{data.provider}</span>}
          <span className="element-meta has-text-grey">
            <span className="tag is-rounded">{t(`contracts.status.${data.status}`)}</span>
            {data.costAmount !== undefined && (
              <span>
                {formatMoney(data.costAmount, data.costCurrency, i18n.language)}
                {data.costInterval !== undefined && ` · ${t(`contracts.interval.${data.costInterval}`)}`}
              </span>
            )}
            {active && data.nextCancellationDate !== undefined && (
              <span>{t('contracts.cancelBy', { date: formatDate(data.nextCancellationDate, i18n.language) })}</span>
            )}
          </span>
        </span>
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
    </li>
  );
});
