import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';

export const ALL_PROJECTS_VALUE = '';

interface ProjectFilterProps {
  value: string | null;
  onChange: (projectId: string | null) => void;
}

/** Limits a list to one project of the shown life areas; by default all projects are listed. */
export const ProjectFilter = observer(function ProjectFilter({ value, onChange }: ProjectFilterProps) {
  const { t } = useTranslation();
  const { projectCatalogStore, lifeAreaStore } = useStores();
  const shown = lifeAreaStore.query.area ?? lifeAreaStore.visibleAreas;
  const options = projectCatalogStore.projects.filter(
    (project) => project.status !== 'PROPOSED' && shown.includes(project.area),
  );
  const current =
    value === null || options.some((project) => project.id === value)
      ? null
      : { id: value, name: projectCatalogStore.nameOf(value) ?? value };

  return (
    <div className="select is-small project-filter">
      <select
        aria-label={t('projects.filterLabel')}
        value={value ?? ALL_PROJECTS_VALUE}
        onChange={(event) => {
          onChange(event.target.value === ALL_PROJECTS_VALUE ? null : event.target.value);
        }}
      >
        <option value={ALL_PROJECTS_VALUE}>{t('projects.all')}</option>
        {current !== null && <option value={current.id}>{current.name}</option>}
        {options.map((project) => (
          <option key={project.id} value={project.id}>
            {project.name}
          </option>
        ))}
      </select>
    </div>
  );
});
