import { FolderKanban } from 'lucide-react';
import { observer } from 'mobx-react-lite';

import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';

const ICON_SIZE = 12;

/** The project of an element in a list: its name as small tag, nothing without (known) project. */
export const ProjectTag = observer(function ProjectTag({ projectId }: { projectId: string | undefined }) {
  const { projectCatalogStore } = useStores();
  const name = projectCatalogStore.nameOf(projectId);
  if (name === undefined) {
    return null;
  }
  return (
    <span className="tag is-light is-rounded project-tag">
      <FolderKanban size={ICON_SIZE} aria-hidden="true" />
      <span>{name}</span>
    </span>
  );
});

/** The project of an element on its detail page, nothing without (known) project. */
export const ProjectOrigin = observer(function ProjectOrigin({ projectId }: { projectId: string | undefined }) {
  const { t } = useTranslation();
  const { projectCatalogStore } = useStores();
  const name = projectCatalogStore.nameOf(projectId);
  if (name === undefined) {
    return null;
  }
  return (
    <p className="element-origin">
      <FolderKanban size={ICON_SIZE + 2} aria-hidden="true" />
      <span>{t('projects.origin', { name })}</span>
    </p>
  );
});
