import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';

import { PATHS, projectPath } from '../navigation';
import { useStores } from '../stores';
import { MAX_PROJECT_DESCRIPTION_LENGTH, MAX_PROJECT_NAME_LENGTH } from './ProjectDetailPage';

const IDS = {
  name: 'new-project-name',
  nameHelp: 'new-project-name-help',
  description: 'new-project-description',
} as const;

export const ProjectNewPage = observer(function ProjectNewPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { projectStore: store } = useStores();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [nameMissing, setNameMissing] = useState(false);
  useEffect(() => {
    store.clearSaveError();
  }, [store]);

  const nameError = nameMissing
    ? t('projectNew.nameMissing')
    : store.saveError === 'conflict'
      ? t('projectNew.nameTaken')
      : null;

  const create = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    setNameMissing(trimmedName === '');
    if (trimmedName === '') {
      return;
    }
    const trimmedDescription = description.trim();
    const id = await store.create({
      name: trimmedName,
      ...(trimmedDescription === '' ? {} : { description: trimmedDescription }),
    });
    if (id !== null) {
      await navigate(projectPath(id));
    }
  };

  return (
    <section className="page">
      <h1 className="title">{t('projectNew.title')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('projectNew.lead')}</p>
      <form
        className="box element-form"
        aria-label={t('projectNew.formLabel')}
        noValidate
        onSubmit={(event) => void create(event)}
      >
        <div className="field">
          <label className="label" htmlFor={IDS.name}>
            {t('projectNew.nameLabel')}
          </label>
          <div className="control">
            <input
              id={IDS.name}
              className={nameError === null ? 'input' : 'input is-danger'}
              value={name}
              maxLength={MAX_PROJECT_NAME_LENGTH}
              aria-invalid={nameError !== null}
              aria-describedby={IDS.nameHelp}
              onChange={(event) => {
                setName(event.target.value);
                setNameMissing(false);
              }}
            />
          </div>
          {nameError !== null && (
            <p id={IDS.nameHelp} className="help is-danger">
              {nameError}
            </p>
          )}
        </div>
        <div className="field">
          <label className="label" htmlFor={IDS.description}>
            {t('projectNew.descriptionLabel')}
          </label>
          <div className="control">
            <textarea
              id={IDS.description}
              className="textarea"
              rows={4}
              value={description}
              maxLength={MAX_PROJECT_DESCRIPTION_LENGTH}
              onChange={(event) => {
                setDescription(event.target.value);
              }}
            />
          </div>
        </div>
        {store.saveError === 'invalid' && (
          <p className="notification is-danger is-light" role="alert">
            {t('projectNew.invalid')}
          </p>
        )}
        {store.saveError === 'failed' && (
          <p className="notification is-danger is-light" role="alert">
            {t('projectNew.failed')}
          </p>
        )}
        <div className="buttons is-right">
          <Link className="button" to={PATHS.projects}>
            {t('projectNew.cancel')}
          </Link>
          <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
            {t('projectNew.create')}
          </button>
        </div>
      </form>
    </section>
  );
});
