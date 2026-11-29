import { Archive, ArchiveRestore, Check, ChevronLeft, X } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import type { ProjectDto } from '../api';
import { alertPath, appointmentPath, ID_PARAMETER, notePath, PATHS, taskPath } from '../navigation';
import { useStores, type ProjectElementKind } from '../stores';
import { RelativeTime } from '../ui';
import { LifeAreaDetail } from './LifeArea';
import { formatDateTime } from './taskDates';

export const MAX_PROJECT_NAME_LENGTH = 200;
export const MAX_PROJECT_DESCRIPTION_LENGTH = 2000;
const ICON_SIZE = 16;
const IDS = {
  name: 'project-name',
  nameHelp: 'project-name-help',
  description: 'project-description',
} as const;
const ELEMENT_KINDS: readonly ProjectElementKind[] = ['tasks', 'appointments', 'notes', 'alerts'];
const ELEMENT_PATHS: Record<ProjectElementKind, (id: string) => string> = {
  tasks: taskPath,
  appointments: appointmentPath,
  notes: notePath,
  alerts: alertPath,
};

export const ProjectDetailPage = observer(function ProjectDetailPage() {
  const { t } = useTranslation();
  const { projectStore: store, projectElementsStore } = useStores();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    void store.load(id);
    void projectElementsStore.load(id);
  }, [store, projectElementsStore, id]);

  const project = store.id === id ? store.project : null;

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={PATHS.projects}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('projectDetail.back')}</span>
      </Link>
      {project === null ? (
        <ProjectLoadMessage />
      ) : (
        // A new version (saved, status changed or reloaded) resets the form to the stored state.
        <ProjectDetail key={project.audit.version} project={project} />
      )}
    </section>
  );
});

const ProjectLoadMessage = observer(function ProjectLoadMessage() {
  const { t } = useTranslation();
  const { projectStore: store } = useStores();

  if (store.loadState === 'notFound') {
    return (
      <div className="box">
        <h1 className="title is-4">{t('projectDetail.notFound')}</h1>
        <p className="has-text-grey">{t('projectDetail.notFoundText')}</p>
      </div>
    );
  }
  if (store.loadState === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('projectDetail.loadError')}</p>
        <button type="button" className="button is-small" onClick={() => void store.reload()}>
          {t('projectDetail.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('projectDetail.formLabel')} />;
});

const ProjectDetail = observer(function ProjectDetail({ project }: { project: ProjectDto }) {
  const { t, i18n } = useTranslation();
  const { projectStore: store } = useStores();
  const { data, audit } = project;
  const loading = store.statusChanging ? ' is-loading' : '';

  return (
    <>
      <div className="element-heading">
        <h1 className="title">{data.name}</h1>
        <div className="buttons">
          {data.status === 'PROPOSED' && (
            <>
              <button type="button" className={`button is-primary${loading}`} onClick={() => void store.confirm()}>
                <Check size={ICON_SIZE} aria-hidden="true" />
                <span>{t('projectDetail.confirm')}</span>
              </button>
              <button type="button" className={`button${loading}`} onClick={() => void store.reject()}>
                <X size={ICON_SIZE} aria-hidden="true" />
                <span>{t('projectDetail.reject')}</span>
              </button>
            </>
          )}
          {data.status === 'ACTIVE' && (
            <button
              type="button"
              className={`button is-primary is-outlined${loading}`}
              onClick={() => void store.archive()}
            >
              <Archive size={ICON_SIZE} aria-hidden="true" />
              <span>{t('projectDetail.archive')}</span>
            </button>
          )}
          {data.status === 'ARCHIVED' && (
            <button
              type="button"
              className={`button is-primary is-outlined${loading}`}
              onClick={() => void store.reactivate()}
            >
              <ArchiveRestore size={ICON_SIZE} aria-hidden="true" />
              <span>{t('projectDetail.reactivate')}</span>
            </button>
          )}
        </div>
      </div>
      <p className="element-meta-line is-size-7 has-text-grey">
        <span className="tag is-rounded">{t(`projects.status.${data.status}`)}</span>
        <span>
          {t('taskDetail.version', { version: audit.version })} · {t('taskDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
      </p>
      {data.status === 'PROPOSED' && (
        <p className="notification is-link is-light">{t('projectDetail.suggestionHint')}</p>
      )}
      {data.status === 'ARCHIVED' && <p className="notification is-light">{t('projectDetail.archivedHint')}</p>}
      {store.statusError && (
        <p className="notification is-danger is-light" role="alert">
          {t('projectDetail.statusFailed')}
        </p>
      )}
      {store.saveError === 'conflict' && (
        <div className="notification is-link is-light element-conflict" role="alert">
          <div>
            <p className="has-text-weight-semibold">{t('projectDetail.conflict')}</p>
            <p className="is-size-7">{t('projectDetail.conflictText')}</p>
          </div>
          <button type="button" className="button is-small is-link is-outlined" onClick={() => void store.reload()}>
            {t('projectDetail.reload')}
          </button>
        </div>
      )}
      <ProjectForm project={project} />
      <section className="box" aria-labelledby="project-origin-title">
        <LifeAreaDetail area={data.area} />
        <p className="is-size-7 has-text-grey">
          {t('projectDetail.created', { date: formatDateTime(audit.createdDate, i18n.language) })} ·{' '}
          {t('projectDetail.modified', { date: formatDateTime(audit.lastModifiedDate, i18n.language) })}
        </p>
      </section>
      <ProjectElements />
    </>
  );
});

const ProjectForm = observer(function ProjectForm({ project }: { project: ProjectDto }) {
  const { t } = useTranslation();
  const { projectStore: store } = useStores();
  const [name, setName] = useState(project.data.name);
  const [description, setDescription] = useState(project.data.description ?? '');
  const [nameMissing, setNameMissing] = useState(false);
  const editable = project.data.status === 'PROPOSED' || project.data.status === 'ACTIVE';

  const discard = () => {
    setName(project.data.name);
    setDescription(project.data.description ?? '');
    setNameMissing(false);
  };

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    setNameMissing(trimmedName === '');
    if (trimmedName === '') {
      return;
    }
    const trimmedDescription = description.trim();
    await store.save({ name: trimmedName, ...(trimmedDescription === '' ? {} : { description: trimmedDescription }) });
  };

  return (
    <form
      className="box element-form"
      aria-label={t('projectDetail.formLabel')}
      noValidate
      onSubmit={(event) => void save(event)}
    >
      <div className="field">
        <label className="label" htmlFor={IDS.name}>
          {t('projectDetail.nameLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.name}
            className={nameMissing ? 'input is-danger' : 'input'}
            value={name}
            disabled={!editable}
            maxLength={MAX_PROJECT_NAME_LENGTH}
            aria-invalid={nameMissing}
            aria-describedby={IDS.nameHelp}
            onChange={(event) => {
              setName(event.target.value);
              setNameMissing(false);
            }}
          />
        </div>
        {nameMissing && (
          <p id={IDS.nameHelp} className="help is-danger">
            {t('projectDetail.nameMissing')}
          </p>
        )}
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.description}>
          {t('projectDetail.descriptionLabel')}
        </label>
        <div className="control">
          <textarea
            id={IDS.description}
            className="textarea"
            rows={4}
            value={description}
            disabled={!editable}
            maxLength={MAX_PROJECT_DESCRIPTION_LENGTH}
            onChange={(event) => {
              setDescription(event.target.value);
            }}
          />
        </div>
      </div>
      {store.saveError === 'invalid' && (
        <p className="notification is-danger is-light" role="alert">
          {t('projectDetail.invalid')}
        </p>
      )}
      {store.saveError === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('projectDetail.saveFailed')}
        </p>
      )}
      {editable && (
        <div className="buttons is-right">
          <button type="button" className="button" onClick={discard}>
            {t('projectDetail.discard')}
          </button>
          <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
            {t('projectDetail.save')}
          </button>
        </div>
      )}
    </form>
  );
});

const ProjectElements = observer(function ProjectElements() {
  const { t } = useTranslation();
  const { projectElementsStore: store } = useStores();
  const empty = ELEMENT_KINDS.every((kind) => store.groups[kind].totalCount === 0);

  return (
    <section className="box" aria-labelledby="project-elements-title">
      <h2 id="project-elements-title" className="title is-6">
        {t('projectDetail.elements')}
      </h2>
      {store.loadError && (
        <p className="notification is-danger is-light" role="alert">
          {t('projectDetail.elementsError')}
        </p>
      )}
      {empty && !store.loadError && <p className="has-text-grey">{t('projectDetail.elementsEmpty')}</p>}
      {ELEMENT_KINDS.filter((kind) => store.groups[kind].totalCount > 0).map((kind) => {
        const { items, totalCount } = store.groups[kind];
        return (
          <div key={kind} className="project-elements-group">
            <h3 className="is-size-7 has-text-weight-semibold">
              {t(`projectDetail.group.${kind}`)} ({totalCount})
            </h3>
            <ul>
              {items.map((item) => (
                <li key={item.id}>
                  <Link to={ELEMENT_PATHS[kind](item.id)}>{item.title}</Link>
                </li>
              ))}
            </ul>
            {totalCount > items.length && (
              <p className="is-size-7 has-text-grey">{t('projectDetail.more', { count: totalCount - items.length })}</p>
            )}
          </div>
        );
      })}
    </section>
  );
});
