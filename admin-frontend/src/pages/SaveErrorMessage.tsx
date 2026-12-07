import { useTranslation } from 'react-i18next';

import type { SaveError } from '../stores';

export function SaveErrorMessage({ error }: { error: SaveError | null }) {
  const { t } = useTranslation();
  if (error === null) {
    return null;
  }
  return <div className="notification is-danger is-light">{t(`saveError.${error}`)}</div>;
}
