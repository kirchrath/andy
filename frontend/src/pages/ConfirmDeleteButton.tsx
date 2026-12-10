import { Trash2 } from 'lucide-react';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';

const ICON_SIZE = 16;

interface ConfirmDeleteButtonProps {
  busy: boolean;
  onConfirm: () => void;
}

/** Deleting needs a second click. */
export function ConfirmDeleteButton({ busy, onConfirm }: ConfirmDeleteButtonProps) {
  const { t } = useTranslation();
  const [asking, setAsking] = useState(false);

  if (!asking) {
    return (
      <button
        type="button"
        className="button is-danger is-outlined"
        onClick={() => {
          setAsking(true);
        }}
      >
        <Trash2 size={ICON_SIZE} aria-hidden="true" />
        <span>{t('finance.delete')}</span>
      </button>
    );
  }
  return (
    <span className="finance-actions" role="group" aria-label={t('finance.deleteConfirm')}>
      <span className="has-text-weight-semibold">{t('finance.deleteConfirm')}</span>
      <button type="button" className={busy ? 'button is-danger is-loading' : 'button is-danger'} onClick={onConfirm}>
        {t('finance.deleteYes')}
      </button>
      <button
        type="button"
        className="button"
        onClick={() => {
          setAsking(false);
        }}
      >
        {t('finance.deleteNo')}
      </button>
    </span>
  );
}
