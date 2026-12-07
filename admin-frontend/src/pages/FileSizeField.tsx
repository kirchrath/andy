import { useTranslation } from 'react-i18next';

import { formatBytes } from '../format';

interface FileSizeFieldProps {
  value: string;
  onChange: (value: string) => void;
  required: boolean;
  /** Shown below the empty field. */
  emptyHelp: string;
}

/** The largest file per upload in bytes, as the API takes it, with the size in binary units beside it. */
export function FileSizeField({ value, onChange, required, emptyHelp }: FileSizeFieldProps) {
  const { t, i18n } = useTranslation();
  const bytes = Number(value);
  const valid = value !== '' && Number.isInteger(bytes) && bytes > 0;
  return (
    <div className="field">
      <label className="label" htmlFor="maxFileSizeBytes">
        {t('tenant.maxFileSizeBytes')}
      </label>
      <div className="control">
        <input
          id="maxFileSizeBytes"
          className="input"
          type="number"
          min={1}
          step={1}
          required={required}
          value={value}
          onChange={(event) => {
            onChange(event.target.value);
          }}
        />
      </div>
      <p className="help">{valid ? formatBytes(bytes, i18n.language) : emptyHelp}</p>
    </div>
  );
}
