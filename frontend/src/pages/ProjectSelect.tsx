import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';

import type { LifeAreaDto } from '../api';
import { useStores } from '../stores';

export const NO_PROJECT = '';

interface ProjectSelectProps {
  id: string;
  label: string;
  /** Only the active projects of this area can be chosen. */
  area: LifeAreaDto;
  value: string | undefined;
  onChange: (projectId: string | undefined) => void;
  help?: string;
}

/** Choice of the project of an input or element: no project or one of the active projects of the area. */
export const ProjectSelect = observer(function ProjectSelect({
  id,
  label,
  area,
  value,
  onChange,
  help,
}: ProjectSelectProps) {
  const { t } = useTranslation();
  const { projectCatalogStore } = useStores();
  const options = projectCatalogStore.selectableIn(area);
  // A project that is archived since (or not loaded yet) stays selectable, so that saving keeps it.
  const current =
    value === undefined || options.some((project) => project.id === value)
      ? null
      : { id: value, name: projectCatalogStore.nameOf(value) ?? value };

  return (
    <div className="field">
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <div className="control">
        <div className="select is-fullwidth">
          <select
            id={id}
            value={value ?? NO_PROJECT}
            onChange={(event) => {
              onChange(event.target.value === NO_PROJECT ? undefined : event.target.value);
            }}
          >
            <option value={NO_PROJECT}>{t('projects.none')}</option>
            {current !== null && <option value={current.id}>{current.name}</option>}
            {options.map((project) => (
              <option key={project.id} value={project.id}>
                {project.name}
              </option>
            ))}
          </select>
        </div>
      </div>
      {help !== undefined && <p className="help">{help}</p>}
    </div>
  );
});
