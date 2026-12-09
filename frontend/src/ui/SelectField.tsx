interface SelectOption {
  value: string;
  label: string;
}

interface SelectFieldProps {
  label: string;
  options: readonly SelectOption[];
  value: string;
  onChange: (value: string) => void;
  className?: string;
}

/** A compact selection from a list, e.g. in the header. */
export function SelectField({ label, options, value, onChange, className }: SelectFieldProps) {
  return (
    <div className={className === undefined ? 'select is-small' : `select is-small ${className}`}>
      <select
        aria-label={label}
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      >
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </div>
  );
}
