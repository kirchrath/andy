import { Ban, ChevronLeft, CircleCheck, RotateCcw } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import type { ContractDto } from '../api';
import { PATHS, ID_PARAMETER } from '../navigation';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';
import { formatDateTime, fromDueDateInput, toDueDateInput } from './taskDates';
import { ElementOrigin } from './ElementOrigin';
import { LifeAreaDetail } from './LifeArea';
import { ProjectOrigin } from './ProjectTag';
import { ProjectSelect } from './ProjectSelect';
import { TagEditor } from './TagEditor';

const MAX_COUNTERPARTY_LENGTH = 500;
const MAX_TITLE_LENGTH = 500;
const MAX_DESCRIPTION_LENGTH = 10_000;
const ICON_SIZE = 16;
const IDS = {
  counterparty: 'contract-counterparty',
  counterpartyHelp: 'contract-counterparty-help',
  title: 'contract-title',
  titleHelp: 'contract-title-help',
  description: 'contract-description',
  startDate: 'contract-start-date',
  endDate: 'contract-end-date',
  deadline: 'contract-deadline',
} as const;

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
      <Link className="contract-back has-text-grey" to={PATHS.finance}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('contractDetail.back')}</span>
      </Link>
      {contract === null ? (
        <ContractLoadMessage />
      ) : (
        // A new version (saved, paid, cancelled or reloaded) resets the form to the stored state.
        <ContractDetail key={contract.audit.version} contract={contract} />
      )}
    </section>
  );
});

const ContractLoadMessage = observer(function ContractLoadMessage() {
  const { t } = useTranslation();
  const { contractStore: store } = useStores();

  if (store.loadState === 'notFound') {
    return (
      <div className="box">
        <h1 className="title is-4">{t('contractDetail.notFound')}</h1>
        <p className="has-text-grey">{t('contractDetail.notFoundText')}</p>
      </div>
    );
  }
  if (store.loadState === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('contractDetail.loadError')}</p>
        <button type="button" className="button is-small" onClick={() => void store.reload()}>
          {t('contractDetail.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('contractDetail.formLabel')} />;
});

const ContractDetail = observer(function ContractDetail({ contract }: { contract: ContractDto }) {
  const { t, i18n } = useTranslation();
  const { contractStore: store } = useStores();
  const { data, audit } = contract;
  const active = data.status === 'ACTIVE';
  const changing = store.statusChanging ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined';

  return (
    <>
      <div className="contract-heading">
        <h1 className="title">
          {data.title} · {data.counterparty}
        </h1>
        <div className="buttons">
          {active ? (
            <>
              <button type="button" className={changing} onClick={() => void store.end()}>
                <CircleCheck size={ICON_SIZE} aria-hidden="true" />
                <span>{t('contractDetail.end')}</span>
              </button>
              <button type="button" className="button is-outlined" onClick={() => void store.cancel()}>
                <Ban size={ICON_SIZE} aria-hidden="true" />
                <span>{t('contractDetail.cancel')}</span>
              </button>
            </>
          ) : (
            <button type="button" className={changing} onClick={() => void store.reactivate()}>
              <RotateCcw size={ICON_SIZE} aria-hidden="true" />
              <span>{t('contractDetail.reactivate')}</span>
            </button>
          )}
        </div>
      </div>
      <p className="contract-meta is-size-7 has-text-grey">
        <span className={active ? 'tag is-rounded is-success is-light' : 'tag is-rounded'}>
          {t(`contracts.status.${data.status}`)}
        </span>
        <span>
          {t('contractDetail.version', { version: audit.version })} · {t('contractDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
      </p>
      {store.statusError && (
        <p className="notification is-danger is-light" role="alert">
          {t('contractDetail.statusFailed')}
        </p>
      )}
      {store.saveError === 'conflict' && (
        <div className="notification is-link is-light contract-conflict" role="alert">
          <div>
            <p className="has-text-weight-semibold">{t('contractDetail.conflict')}</p>
            <p className="is-size-7">{t('contractDetail.conflictText')}</p>
          </div>
          <button type="button" className="button is-small is-link is-outlined" onClick={() => void store.reload()}>
            {t('contractDetail.reload')}
          </button>
        </div>
      )}
      <ContractForm contract={contract} />
      <section className="box" aria-labelledby="contract-origin-title">
        <h2 id="contract-origin-title" className="title is-6">
          {t('contractDetail.origin')}
        </h2>
        <ElementOrigin origin={data.origin} />
        <LifeAreaDetail area={data.area} />
        <ProjectOrigin projectId={data.projectId} />
        <p className="is-size-7 has-text-grey">
          {t(data.edited ? 'contractDetail.editedHint' : 'contractDetail.uneditedHint')}
        </p>
        <p className="is-size-7 has-text-grey">
          {t('contractDetail.created', { date: formatDateTime(audit.createdDate, i18n.language) })} ·{' '}
          {t('contractDetail.modified', { date: formatDateTime(audit.lastModifiedDate, i18n.language) })}
          {data.cancelledDate !== undefined &&
            ` · ${t('contractDetail.cancelledOn', { date: formatDateTime(data.cancelledDate, i18n.language) })}`}
        </p>
      </section>
    </>
  );
});

const ContractForm = observer(function ContractForm({ contract }: { contract: ContractDto }) {
  const { t } = useTranslation();
  const { contractStore: store } = useStores();
  const { data } = contract;
  const initialStart = toDueDateInput(data.startDate).date;
  const initialEnd = toDueDateInput(data.endDate).date;
  const initialDeadline = toDueDateInput(data.cancellationDeadline).date;
  const initialDescription = data.description ?? '';
  const [counterparty, setCounterparty] = useState(data.counterparty);
  const [title, setTitle] = useState(data.title);
  const [description, setDescription] = useState(initialDescription);
  const [startDate, setStartDate] = useState(initialStart);
  const [endDate, setEndDate] = useState(initialEnd);
  const [deadline, setDeadline] = useState(initialDeadline);
  const [projectId, setProjectId] = useState(data.projectId);
  const [tags, setTags] = useState<string[]>(data.tags);
  const [counterpartyMissing, setCounterpartyMissing] = useState(false);
  const [titleMissing, setTitleMissing] = useState(false);

  const discard = () => {
    setCounterparty(data.counterparty);
    setTitle(data.title);
    setDescription(initialDescription);
    setStartDate(initialStart);
    setEndDate(initialEnd);
    setDeadline(initialDeadline);
    setProjectId(data.projectId);
    setTags(data.tags);
    setCounterpartyMissing(false);
    setTitleMissing(false);
  };

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedCounterparty = counterparty.trim();
    const trimmedTitle = title.trim();
    setCounterpartyMissing(trimmedCounterparty === '');
    setTitleMissing(trimmedTitle === '');
    if (trimmedCounterparty === '' || trimmedTitle === '') {
      return;
    }
    const trimmedDescription = description.trim();
    const start = fromDueDateInput({ date: startDate, time: '' });
    const end = fromDueDateInput({ date: endDate, time: '' });
    const cancellationDeadline = fromDueDateInput({ date: deadline, time: '' });
    await store.save({
      counterparty: trimmedCounterparty,
      title: trimmedTitle,
      ...(trimmedDescription === '' ? {} : { description: trimmedDescription }),
      ...(start === undefined ? {} : { startDate: start }),
      ...(end === undefined ? {} : { endDate: end }),
      ...(cancellationDeadline === undefined ? {} : { cancellationDeadline }),
      ...(projectId === undefined ? {} : { projectId }),
      tags,
    });
  };

  const counterpartyError = counterpartyMissing ? t('contractDetail.counterpartyMissing') : null;
  const titleError = titleMissing ? t('contractDetail.titleMissing') : null;

  return (
    <form
      className="box contract-form"
      aria-label={t('contractDetail.formLabel')}
      noValidate
      onSubmit={(event) => void save(event)}
    >
      <div className="field">
        <label className="label" htmlFor={IDS.counterparty}>
          {t('contractDetail.counterpartyLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.counterparty}
            className={counterpartyError === null ? 'input' : 'input is-danger'}
            value={counterparty}
            maxLength={MAX_COUNTERPARTY_LENGTH}
            aria-invalid={counterpartyError !== null}
            aria-describedby={IDS.counterpartyHelp}
            onChange={(event) => {
              setCounterparty(event.target.value);
              setCounterpartyMissing(false);
            }}
          />
        </div>
        {counterpartyError !== null && (
          <p id={IDS.counterpartyHelp} className="help is-danger">
            {counterpartyError}
          </p>
        )}
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.title}>
          {t('contractDetail.titleLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.title}
            className={titleError === null ? 'input' : 'input is-danger'}
            value={title}
            maxLength={MAX_TITLE_LENGTH}
            aria-invalid={titleError !== null}
            aria-describedby={IDS.titleHelp}
            onChange={(event) => {
              setTitle(event.target.value);
              setTitleMissing(false);
            }}
          />
        </div>
        {titleError !== null && (
          <p id={IDS.titleHelp} className="help is-danger">
            {titleError}
          </p>
        )}
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.description}>
          {t('contractDetail.descriptionLabel')}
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
      <div className="columns is-mobile is-multiline contract-due">
        <DateField
          id={IDS.startDate}
          label={t('contractDetail.startDateLabel')}
          value={startDate}
          onChange={setStartDate}
        />
        <DateField id={IDS.endDate} label={t('contractDetail.endDateLabel')} value={endDate} onChange={setEndDate} />
        <DateField
          id={IDS.deadline}
          label={t('contractDetail.deadlineLabel')}
          value={deadline}
          onChange={setDeadline}
        />
      </div>
      <ProjectSelect
        id="contract-project"
        label={t('projects.fieldLabel')}
        area={data.area}
        value={projectId}
        onChange={setProjectId}
        help={t('projects.editHint')}
      />
      <TagEditor id="contract-tags" kind="contracts" area={data.area} value={tags} onChange={setTags} />
      {store.saveError === 'invalid' && (
        <p className="notification is-danger is-light" role="alert">
          {t('contractDetail.invalid')}
        </p>
      )}
      {store.saveError === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('contractDetail.saveFailed')}
        </p>
      )}
      <div className="buttons is-right">
        <button type="button" className="button" onClick={discard}>
          {t('contractDetail.discard')}
        </button>
        <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('contractDetail.save')}
        </button>
      </div>
    </form>
  );
});

const DateField = observer(function DateField({
  id,
  label,
  value,
  onChange,
}: {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
}) {
  return (
    <div className="column is-full-mobile">
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <input
        id={id}
        className="input"
        type="date"
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      />
    </div>
  );
});
