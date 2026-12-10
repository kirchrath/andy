import { useTranslation } from 'react-i18next';

import type { LoadState } from '../stores';

interface LoadMessageProps {
  state: LoadState;
  onRetry: () => void;
}

/** What is shown instead of a contract or invoice that is not there (yet). */
export function FinanceLoadMessage({ state, onRetry }: LoadMessageProps) {
  const { t } = useTranslation();
  if (state === 'notFound') {
    return (
      <div className="box">
        <h1 className="title is-4">{t('finance.notFound')}</h1>
        <p className="has-text-grey">{t('finance.notFoundText')}</p>
      </div>
    );
  }
  if (state === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('finance.loadError')}</p>
        <button type="button" className="button is-small" onClick={onRetry}>
          {t('finance.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('finance.loading')} />;
}

interface SaveNoticesProps {
  error: 'conflict' | 'invalid' | 'failed' | null;
  onReload: () => void;
}

/** The reason why a change was not saved. */
export function FinanceSaveNotices({ error, onReload }: SaveNoticesProps) {
  const { t } = useTranslation();
  if (error === 'conflict') {
    return (
      <div className="notification is-link is-light element-conflict" role="alert">
        <div>
          <p className="has-text-weight-semibold">{t('finance.conflict')}</p>
          <p className="is-size-7">{t('finance.conflictText')}</p>
        </div>
        <button type="button" className="button is-small is-link is-outlined" onClick={onReload}>
          {t('finance.reload')}
        </button>
      </div>
    );
  }
  if (error === null) {
    return null;
  }
  return (
    <p className="notification is-danger is-light" role="alert">
      {t(error === 'invalid' ? 'finance.invalid' : 'finance.saveFailed')}
    </p>
  );
}
