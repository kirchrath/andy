import type { HTMLInputTypeAttribute } from 'react';

interface FormFieldProps {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  type?: HTMLInputTypeAttribute;
  maxLength?: number;
  step?: string;
  min?: number;
  disabled?: boolean;
  error?: string | undefined;
}

/** A labelled input of a form; with `error` the field is marked and the text shown. */
export function FormField({
  id,
  label,
  value,
  onChange,
  type = 'text',
  maxLength,
  step,
  min,
  disabled,
  error,
}: FormFieldProps) {
  return (
    <div className="field">
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <div className="control">
        <input
          id={id}
          className={error === undefined ? 'input' : 'input is-danger'}
          type={type}
          value={value}
          maxLength={maxLength}
          step={step}
          min={min}
          disabled={disabled}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : `${id}-help`}
          onChange={(event) => {
            onChange(event.target.value);
          }}
        />
      </div>
      {error !== undefined && (
        <p id={`${id}-help`} className="help is-danger">
          {error}
        </p>
      )}
    </div>
  );
}
