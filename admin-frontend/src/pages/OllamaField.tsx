import { useTranslation } from 'react-i18next';

interface OllamaFieldProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
}

export function OllamaField({ checked, onChange }: OllamaFieldProps) {
  const { t } = useTranslation();
  return (
    <div className="field">
      <label className="checkbox" htmlFor="ollamaAllowed">
        <input
          id="ollamaAllowed"
          type="checkbox"
          checked={checked}
          onChange={(event) => {
            onChange(event.target.checked);
          }}
        />{' '}
        {t('tenant.ollamaAllowed')}
      </label>
      <p className="help">{t('tenant.ollamaAllowedHelp')}</p>
    </div>
  );
}
