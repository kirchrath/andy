import { tagsOf } from './askText';

/** A field for a list of tags separated by commas; the tags are handed over when the field is left. */
export function AskTagsField({
  id,
  label,
  value,
  disabled,
  onCommit,
}: {
  id: string;
  label: string;
  value: readonly string[];
  disabled: boolean;
  onCommit: (tags: string[]) => void;
}) {
  return (
    <div className="field">
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <input
        id={id}
        className="input"
        type="text"
        defaultValue={value.join(', ')}
        disabled={disabled}
        onBlur={(event) => {
          onCommit(tagsOf(event.target.value));
        }}
      />
    </div>
  );
}
