import { useTranslation } from 'react-i18next';

export function LoadFailed({ onRetry }: { onRetry: () => void }) {
  const { t } = useTranslation();
  return (
    <div className="notification is-danger is-light">
      <p>{t('common.loadFailed')}</p>
      <button type="button" className="button is-small mt-2" onClick={onRetry}>
        {t('common.retry')}
      </button>
    </div>
  );
}
