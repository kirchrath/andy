import { RefreshCw } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { GraphNodeDto } from '../api';
import {
  alertPath,
  appointmentPath,
  contractPath,
  invoicePath,
  notePath,
  projectPath,
  taskPath,
  shoppingItemPath,
} from '../navigation';
import { GRAPH_MAX_LIMIT, GRAPH_MIN_LIMIT, NODE_KINDS, useStores } from '../stores';
import { FORCE_LAYOUT_MAX, KIND_COLORS } from './graphElements';
import { GraphCanvas } from './GraphCanvas';
import { ProjectFilter } from './ProjectFilter';

const TAG_FILTER_ALL = '';
const TAG_KINDS = ['tasks', 'notes', 'appointments', 'alerts', 'invoices', 'contracts'] as const;

/** The page of the details of an element or project node; none for the hubs (tags and days). */
function detailsPath(node: GraphNodeDto): string | null {
  switch (node.kind) {
    case 'TASK':
      return taskPath(node.id);
    case 'NOTE':
      return notePath(node.id);
    case 'APPOINTMENT':
      return appointmentPath(node.id);
    case 'ALERT':
      return alertPath(node.id);
    case 'INVOICE':
      return invoicePath(node.id);
    case 'CONTRACT':
      return contractPath(node.id);
    case 'SHOPPING_ITEM':
      return shoppingItemPath(node.id);
    case 'PROJECT':
      return projectPath(node.id);
    default:
      return null;
  }
}

export const GraphPage = observer(function GraphPage() {
  const { t } = useTranslation();
  const { graphStore: store, tagSuggestionStore, lifeAreaStore } = useStores();
  const areaKey = lifeAreaStore.query.area?.join() ?? '';

  useEffect(() => {
    void store.enter();
    return () => {
      store.leave();
    };
  }, [store]);

  // The tags in use of the shown areas are the choices of the tag filter.
  useEffect(() => {
    for (const kind of TAG_KINDS) {
      void tagSuggestionStore.load(kind, lifeAreaStore.query);
    }
    // The areas are compared by their content.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tagSuggestionStore, areaKey]);

  const { graph } = store;
  const tags = tagSuggestionStore.allTags;
  const tagOptions = store.tag === null || tags.includes(store.tag) ? tags : [store.tag, ...tags];

  return (
    <section className="page is-wide is-graph">
      <div className="element-heading">
        <h1 className="title">{t('graph.title')}</h1>
        <button type="button" className="button" onClick={() => void store.load()}>
          <RefreshCw size={16} aria-hidden="true" />
          <span>{t('graph.refresh')}</span>
        </button>
      </div>
      <p className="subtitle is-6 has-text-grey">{t('graph.lead')}</p>
      <GraphControls tagOptions={tagOptions} />
      {store.loadError && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('graph.loadError')}</p>
          <button type="button" className="button is-small" onClick={() => void store.load()}>
            {t('graph.retry')}
          </button>
        </div>
      )}
      {graph !== null && (
        <>
          <p className="is-size-7 has-text-grey graph-summary">
            {t('graph.summary', { nodes: graph.nodes.length, edges: graph.edges.length })}
          </p>
          {graph.truncated && (
            <p className="notification is-warning is-light is-size-7" role="status">
              {t('graph.truncated', { shown: graph.shownElements, matching: graph.matchingElements })}
            </p>
          )}
          {graph.nodes.length > FORCE_LAYOUT_MAX && (
            <p className="notification is-info is-light is-size-7" role="status">
              {t('graph.simpleLayout', { count: FORCE_LAYOUT_MAX })}
            </p>
          )}
          {graph.nodes.length === 0 && !store.loading && <p className="has-text-grey">{t('graph.empty')}</p>}
          <div className={store.loading ? 'box graph-box is-loading' : 'box graph-box'}>
            <GraphCanvas
              graph={graph}
              selectedId={store.selectedId}
              onSelect={(id) => {
                store.select(id);
              }}
              label={t('graph.canvasLabel')}
            />
            <GraphLegend />
          </div>
          <GraphNodeInfo />
        </>
      )}
    </section>
  );
});

const GraphControls = observer(function GraphControls({ tagOptions }: { tagOptions: string[] }) {
  const { t } = useTranslation();
  const { graphStore: store } = useStores();
  const [limit, setLimit] = useState(String(store.limit));

  const commitLimit = async () => {
    await store.changeLimit(Number(limit));
    // The store keeps the number within the allowed range; the field shows what applies.
    setLimit(String(store.limit));
  };

  return (
    <section className="graph-controls box" aria-label={t('graph.controls')}>
      <div className="chip-group" role="group" aria-label={t('graph.kindsLabel')}>
        {NODE_KINDS.map((kind) => (
          <button
            key={kind}
            type="button"
            className={
              store.kinds.includes(kind)
                ? 'button is-small is-rounded is-primary chip'
                : 'button is-small is-rounded chip'
            }
            aria-pressed={store.kinds.includes(kind)}
            onClick={() => void store.toggleKind(kind)}
          >
            {t(`graph.kind.${kind}`)}
          </button>
        ))}
      </div>
      <div className="graph-filters">
        <ProjectFilter value={store.project} onChange={(project) => void store.changeProject(project)} />
        <div className="select is-small">
          <select
            aria-label={t('tags.filterLabel')}
            value={store.tag ?? TAG_FILTER_ALL}
            onChange={(event) => {
              void store.changeTag(event.target.value === TAG_FILTER_ALL ? null : event.target.value);
            }}
          >
            <option value={TAG_FILTER_ALL}>{t('tags.all')}</option>
            {tagOptions.map((tag) => (
              <option key={tag} value={tag}>
                {tag}
              </option>
            ))}
          </select>
        </div>
        <label className="graph-field is-size-7">
          <span>{t('graph.from')}</span>
          <input
            type="date"
            className="input is-small"
            value={store.from}
            onChange={(event) => void store.changePeriod(event.target.value, store.to)}
          />
        </label>
        <label className="graph-field is-size-7">
          <span>{t('graph.to')}</span>
          <input
            type="date"
            className="input is-small"
            value={store.to}
            onChange={(event) => void store.changePeriod(store.from, event.target.value)}
          />
        </label>
        <label className="graph-field is-size-7">
          <span>{t('graph.limit', { min: GRAPH_MIN_LIMIT, max: GRAPH_MAX_LIMIT })}</span>
          <input
            type="number"
            className="input is-small graph-limit"
            min={GRAPH_MIN_LIMIT}
            max={GRAPH_MAX_LIMIT}
            step={100}
            value={limit}
            onChange={(event) => {
              setLimit(event.target.value);
            }}
            onBlur={() => void commitLimit()}
            onKeyDown={(event) => {
              if (event.key === 'Enter') {
                event.preventDefault();
                void commitLimit();
              }
            }}
          />
        </label>
        <label className="checkbox is-size-7">
          <input type="checkbox" checked={store.all} onChange={(event) => void store.changeAll(event.target.checked)} />
          <span> {t('graph.all')}</span>
        </label>
      </div>
    </section>
  );
});

const GraphLegend = observer(function GraphLegend() {
  const { t } = useTranslation();
  return (
    <ul className="graph-legend is-size-7" aria-label={t('graph.legend')}>
      {NODE_KINDS.map((kind) => (
        <li key={kind}>
          <span className="graph-legend-dot" style={{ backgroundColor: KIND_COLORS[kind] }} aria-hidden="true" />
          {t(`graph.kind.${kind}`)}
        </li>
      ))}
    </ul>
  );
});

const GraphNodeInfo = observer(function GraphNodeInfo() {
  const { t } = useTranslation();
  const { graphStore: store } = useStores();
  const node = store.selected;
  if (node === null) {
    return <p className="is-size-7 has-text-grey">{t('graph.selectHint')}</p>;
  }
  const path = detailsPath(node);
  const canFilter = node.kind === 'TAG' || node.kind === 'DAY' || node.kind === 'PROJECT';
  return (
    <section className="box graph-info" aria-label={t('graph.info')}>
      <h2 className="title is-6">{node.label}</h2>
      <p className="is-size-7 has-text-grey">
        {t(`graph.kind.${node.kind}`)} · {t(`lifeArea.${node.area}`)}
        {node.status !== undefined && ` · ${node.status}`}
        {!node.active && ` · ${t('graph.inactive')}`}
      </p>
      <div className="buttons">
        {path !== null && (
          <Link className="button is-small is-primary" to={path}>
            {t('graph.open')}
          </Link>
        )}
        {canFilter && (
          <button type="button" className="button is-small" onClick={() => void store.filterBy(node)}>
            {t('graph.filterBy')}
          </button>
        )}
      </div>
    </section>
  );
});
