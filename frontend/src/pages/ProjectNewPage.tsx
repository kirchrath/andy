import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';

import type { LifeAreaDto } from '../api';
import { LIFE_AREA_ICONS } from '../lifeAreas';
import { PATHS, projectPath } from '../navigation';
import { ALL_LIFE_AREAS, useStores } from '../stores';
import { ChipGroup } from '../ui';
import { MAX_PROJECT_DESCRIPTION_LENGTH, MAX_PROJECT_NAME_LENGTH } from './ProjectDetailPage';

const ICON_SIZE = 14;
const IDS = {
  name: 'new-project-name',
  nameHelp: 'new-project-name-help',
  description: 'new-project-description',
} as const;

export const ProjectNewPage = observer(function ProjectNewPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { projectStore: store, lifeAreaStore } = useStores();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [nameMissing, setNameMissing] = useState(false);
  // Preset: the shown area, with all areas the one used last for an input.
  const [area, setArea] = useState<LifeAreaDto>(
    lifeAreaStore.filter === ALL_LIFE_AREAS ? lifeAreaStore.inputArea : lifeAreaStore.filter,
  );

  const areaOptions = lifeAreaStore.visibleAreas.map((visible) => {
    const Icon = LIFE_AREA_ICONS[visible];
    return { value: visible, label: t(`lifeArea.${visible}`), icon: <Icon size={ICON_SIZE} aria-hidden="true" /> };
  });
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
      area,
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
        <div className="field">
          <span className="label">{t('lifeArea.label')}</span>
          <ChipGroup label={t('lifeArea.label')} options={areaOptions} value={area} onChange={setArea} />
          <p className="help">{t('projectNew.areaHelp')}</p>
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
