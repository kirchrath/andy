import type { InputListItemDto } from '../api';

/** An input shows its text, shortened to one line; the whole text is its tooltip. */
export function InputText({ item }: { item: InputListItemDto }) {
  return (
    <span className="inbound-event-text" title={item.text}>
      {item.text}
    </span>
  );
}
