import { ChevronRight, Clock } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { ContractListItemDto } from '../api';
import { contractPath } from '../navigation';
import { ALL_CONTRACTS, useStores, type ContractFilter } from '../stores';
import { SegmentedControl } from '../ui';
import { isDeadlineNear, isDeadlinePassed } from './contractDates';
import { formatDueDate } from './taskDates';
import { LifeAreaIcon } from './LifeArea';
import { ProjectFilter } from './ProjectFilter';
import { ProjectTag } from './ProjectTag';
import { TagFilter } from './TagFilter';
import { TagMarks } from './TagMarks';

const ICON_SIZE = 14;
const CHEVRON_SIZE = 18;
const FILTERS: readonly ContractFilter[] = ['ACTIVE', 'CANCELLED', 'ENDED', ALL_CONTRACTS];

/** The list of contracts, the content of the tab "Verträge" of the finance page. */
export const ContractList = observer(function ContractList() {
  const { t } = useTranslation();
  const { contractListStore: store } = useStores();

  useEffect(() => {
    void store.loadInitial();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <>
      <p className="subtitle is-6 has-text-grey">{t('contracts.lead')}</p>
      <div className="contract-list-toolbar">
        <SegmentedControl
          label={t('contracts.filterLabel')}
          options={FILTERS.map((filter) => ({ value: filter, label: t(`contracts.filter.${filter}`) }))}
          value={store.filter}
          onChange={(filter) => void store.changeFilter(filter)}
        />
        <ProjectFilter value={store.project} onChange={(project) => void store.changeProject(project)} />
        <TagFilter kind="contracts" value={store.tag} onChange={(tag) => void store.changeTag(tag)} />
        <span className="is-size-7 has-text-grey">
          {t(`contracts.count.${store.filter}`, { count: store.totalCount })}
        </span>
      </div>
      <section className="box contract-list" aria-label={t('finance.contracts')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('contracts.liveInterrupted')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('contracts.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.refresh()}>
              {t('contracts.retry')}
            </button>
          </div>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t(`contracts.empty.${store.filter}`)}</p>
        )}
        <ul className="contracts">
          {store.items.map((item) => (
            <ContractListEntry key={item.id} item={item} />
          ))}
        </ul>
        {store.hasMore && (
          <button
            type="button"
            className={store.loading ? 'button is-fullwidth is-loading' : 'button is-fullwidth'}
            onClick={() => void store.loadMore()}
          >
            {t('contracts.loadMore')}
          </button>
        )}
      </section>
    </>
  );
});

const ContractListEntry = observer(function ContractListEntry({ item }: { item: ContractListItemDto }) {
  const { t, i18n } = useTranslation();
  const active = item.status === 'ACTIVE';
  const now = new Date();
  const near = active && item.cancellationDeadline !== undefined && isDeadlineNear(item.cancellationDeadline, now);
  const deadline =
    active && item.cancellationDeadline !== undefined && !isDeadlinePassed(item.cancellationDeadline, now)
      ? t('contracts.deadline', { date: formatDueDate(item.cancellationDeadline, i18n.language, now) })
      : null;

  return (
    <li className={active ? 'contract' : 'contract is-done'}>
      <Link className="contract-link" to={contractPath(item.id)}>
        <span className="contract-body">
          <span className="contract-title">{item.title}</span>
          <span className={near ? 'contract-due is-overdue' : 'contract-due has-text-grey'}>
            <LifeAreaIcon area={item.area} />
            <span>{item.counterparty}</span>
            {deadline !== null && (
              <>
                <Clock size={ICON_SIZE} aria-hidden="true" />
                <span>{deadline}</span>
              </>
            )}
            {item.edited && <span className="has-text-grey has-text-weight-normal">· {t('contracts.edited')}</span>}
            <ProjectTag projectId={item.projectId} />
            <TagMarks tags={item.tags} />
          </span>
        </span>
        {!active && <span className="tag is-rounded">{t(`contracts.status.${item.status}`)}</span>}
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
    </li>
  );
});
