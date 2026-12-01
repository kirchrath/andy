import { Check, ChevronRight, FolderKanban, Plus, X } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { ProjectListItemDto } from '../api';
import { NEW_PROJECT_PATH, projectPath } from '../navigation';
import { ALL_PROJECTS, useStores, type ProjectFilter } from '../stores';
import { RelativeTime, SegmentedControl } from '../ui';
import { LifeAreaIcon } from './LifeArea';

const ICON_SIZE = 20;
const SMALL_ICON_SIZE = 16;
const CHEVRON_SIZE = 18;
const FILTERS: readonly ProjectFilter[] = ['ACTIVE', 'PROPOSED', 'ARCHIVED', ALL_PROJECTS];

export const ProjectListPage = observer(function ProjectListPage() {
  const { t } = useTranslation();
  const { projectListStore: store, projectCatalogStore, lifeAreaStore } = useStores();
  const suggestions = projectCatalogStore.suggestionsIn(lifeAreaStore.query.area ?? lifeAreaStore.visibleAreas);

  useEffect(() => {
    void store.loadInitial();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <section className="page is-wide">
      <div className="element-heading">
        <h1 className="title">{t('projects.title')}</h1>
        <Link className="button is-primary" to={NEW_PROJECT_PATH}>
          <Plus size={SMALL_ICON_SIZE} aria-hidden="true" />
          <span>{t('projects.new')}</span>
        </Link>
      </div>
      <p className="subtitle is-6 has-text-grey">{t('projects.lead')}</p>
      {suggestions.length > 0 && store.filter !== 'PROPOSED' && (
        <div className="notification is-link is-light element-conflict" role="status">
          <p>{t('projects.suggestions', { count: suggestions.length })}</p>
          <button
            type="button"
            className="button is-small is-link is-outlined"
            onClick={() => void store.changeFilter('PROPOSED')}
          >
            {t('projects.suggestionsShow')}
          </button>
        </div>
      )}
      <div className="element-list-toolbar">
        <SegmentedControl
          label={t('projects.statusFilterLabel')}
          options={FILTERS.map((filter) => ({ value: filter, label: t(`projects.filter.${filter}`) }))}
          value={store.filter}
          onChange={(filter) => void store.changeFilter(filter)}
        />
        <span className="is-size-7 has-text-grey">
          {t(`projects.count.${store.filter}`, { count: store.totalCount })}
        </span>
      </div>
      <section className="box element-list" aria-label={t('projects.title')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('projects.liveInterrupted')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('projects.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.refresh()}>
              {t('projects.retry')}
            </button>
          </div>
        )}
        {store.actionError && (
          <p className="notification is-danger is-light" role="alert">
            {t('projects.actionFailed')}
          </p>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t(`projects.empty.${store.filter}`)}</p>
        )}
        <ul className="elements">
          {store.items.map((item) => (
            <ProjectListEntry key={item.id} item={item} />
          ))}
        </ul>
        {store.hasMore && (
          <button
            type="button"
            className={store.loading ? 'button is-fullwidth is-loading' : 'button is-fullwidth'}
            onClick={() => void store.loadMore()}
          >
            {t('projects.loadMore')}
          </button>
        )}
      </section>
    </section>
  );
});

const ProjectListEntry = observer(function ProjectListEntry({ item }: { item: ProjectListItemDto }) {
  const { t, i18n } = useTranslation();
  const { projectListStore: store } = useStores();
  const faded = item.status === 'ARCHIVED' || item.status === 'REJECTED';

  return (
    <li className={faded ? 'element is-archived' : 'element'}>
      <Link className="element-link" to={projectPath(item.id)}>
        <FolderKanban className="has-text-grey" size={ICON_SIZE} aria-hidden="true" />
        <span className="element-body">
          <span className="element-title">{item.name}</span>
          {item.description !== undefined && <span className="element-summary has-text-grey">{item.description}</span>}
          <span className="element-meta has-text-grey">
            <LifeAreaIcon area={item.area} />
            {item.status !== 'ACTIVE' && (
              <span className="tag is-light is-rounded">{t(`projects.status.${item.status}`)}</span>
            )}
            <RelativeTime dateTime={item.createdDate} locale={i18n.language} />
          </span>
        </span>
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
      {item.status === 'PROPOSED' && (
        <div className="buttons element-actions">
          <button type="button" className="button is-small is-primary" onClick={() => void store.confirm(item.id)}>
            <Check size={SMALL_ICON_SIZE} aria-hidden="true" />
            <span>{t('projects.confirm')}</span>
          </button>
          <button type="button" className="button is-small" onClick={() => void store.reject(item.id)}>
            <X size={SMALL_ICON_SIZE} aria-hidden="true" />
            <span>{t('projects.reject')}</span>
          </button>
        </div>
      )}
    </li>
  );
});
