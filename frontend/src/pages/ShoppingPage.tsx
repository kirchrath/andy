import { Check, Pencil, Plus, Trash2, X } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { ShoppingItemDto } from '../api';
import { MAX_QUANTITY, MAX_TEXT_LENGTH, useStores } from '../stores';

const ICON_SIZE = 14;

export const ShoppingPage = observer(function ShoppingPage() {
  const { t } = useTranslation();
  const { shoppingStore: store } = useStores();

  useEffect(() => {
    void store.load();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <section className="page">
      <h1 className="title">{t('shopping.title')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('shopping.lead')}</p>
      <AddForm />
      <section className="box task-list" aria-label={t('shopping.title')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('shopping.liveInterrupted')}
          </p>
        )}
        {store.error !== null && (
          <p className="notification is-danger is-light" role="alert">
            {t(`shopping.error.${store.error}`)}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('shopping.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.load()}>
              {t('shopping.retry')}
            </button>
          </div>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t('shopping.empty')}</p>
        )}
        <ul className="tasks" aria-label={t('shopping.openTitle')}>
          {store.open.map((item) => (
            <ShoppingRow key={item.id} item={item} />
          ))}
        </ul>
        {store.checked.length > 0 && (
          <>
            <div className="element-heading">
              <h2 className="title is-6">{t('shopping.checkedTitle')}</h2>
              <button type="button" className="button is-small" onClick={() => void store.removeChecked()}>
                <Trash2 size={ICON_SIZE} aria-hidden="true" />
                <span>{t('shopping.removeChecked')}</span>
              </button>
            </div>
            <ul className="tasks" aria-label={t('shopping.checkedTitle')}>
              {store.checked.map((item) => (
                <ShoppingRow key={item.id} item={item} />
              ))}
            </ul>
          </>
        )}
      </section>
    </section>
  );
});

const AddForm = observer(function AddForm() {
  const { t } = useTranslation();
  const { shoppingStore: store } = useStores();
  const [text, setText] = useState('');
  const [quantity, setQuantity] = useState('1');
  const [textMissing, setTextMissing] = useState(false);

  const add = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmed = text.trim();
    setTextMissing(trimmed === '');
    if (trimmed === '') {
      return;
    }
    if (await store.add(trimmed, toQuantity(quantity))) {
      setText('');
      setQuantity('1');
    }
  };

  return (
    <form className="box shopping-add" noValidate aria-label={t('shopping.addLabel')} onSubmit={(e) => void add(e)}>
      <div className="field has-addons">
        <div className="control is-expanded">
          <input
            className={textMissing ? 'input is-danger' : 'input'}
            aria-label={t('shopping.textLabel')}
            placeholder={t('shopping.textLabel')}
            value={text}
            maxLength={MAX_TEXT_LENGTH}
            onChange={(event) => {
              setText(event.target.value);
              setTextMissing(false);
            }}
          />
        </div>
        <div className="control">
          <input
            className="input shopping-quantity"
            type="number"
            min={1}
            max={MAX_QUANTITY}
            aria-label={t('shopping.quantityLabel')}
            value={quantity}
            onChange={(event) => {
              setQuantity(event.target.value);
            }}
          />
        </div>
        <div className="control">
          <button type="submit" className="button is-primary">
            <Plus size={ICON_SIZE + 2} aria-hidden="true" />
            <span>{t('shopping.add')}</span>
          </button>
        </div>
      </div>
      {textMissing && <p className="help is-danger">{t('shopping.textMissing')}</p>}
    </form>
  );
});

/** Quantity of a number input (empty or valid): a whole number from 1 to the maximum. */
function toQuantity(value: string): number {
  return Math.min(MAX_QUANTITY, Math.max(1, Math.round(Number(value))));
}

const ShoppingRow = observer(function ShoppingRow({ item }: { item: ShoppingItemDto }) {
  const { t } = useTranslation();
  const { shoppingStore: store } = useStores();
  const [editing, setEditing] = useState(false);
  const [text, setText] = useState(item.data.text);
  const [quantity, setQuantity] = useState(String(item.data.quantity));
  const checked = item.data.checked;
  const pending = store.isPending(item.id);

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmed = text.trim();
    if (trimmed !== '' && (await store.save(item, trimmed, toQuantity(quantity)))) {
      setEditing(false);
    }
  };

  const startEditing = () => {
    setText(item.data.text);
    setQuantity(String(item.data.quantity));
    setEditing(true);
  };

  return (
    <li className={checked ? 'task is-done' : 'task'}>
      <button
        type="button"
        className={pending ? 'task-check is-loading' : 'task-check'}
        role="checkbox"
        aria-checked={checked}
        aria-label={t(checked ? 'shopping.uncheck' : 'shopping.check', { text: item.data.text })}
        disabled={pending}
        onClick={() => void store.toggle(item)}
      >
        {checked && <Check size={ICON_SIZE} aria-hidden="true" />}
      </button>
      {editing ? (
        <form className="shopping-edit" onSubmit={(e) => void save(e)}>
          <input
            className="input is-small"
            aria-label={t('shopping.textLabel')}
            value={text}
            maxLength={MAX_TEXT_LENGTH}
            onChange={(event) => {
              setText(event.target.value);
            }}
          />
          <input
            className="input is-small shopping-quantity"
            type="number"
            min={1}
            max={MAX_QUANTITY}
            aria-label={t('shopping.quantityLabel')}
            value={quantity}
            onChange={(event) => {
              setQuantity(event.target.value);
            }}
          />
          <button type="submit" className="button is-small is-primary">
            {t('shopping.save')}
          </button>
          <button
            type="button"
            className="button is-small"
            onClick={() => {
              setEditing(false);
            }}
          >
            <X size={ICON_SIZE} aria-hidden="true" />
            <span>{t('shopping.cancel')}</span>
          </button>
        </form>
      ) : (
        <>
          <span className="task-body">
            <span className="task-title">{item.data.text}</span>
          </span>
          {item.data.quantity > 1 && <span className="tag is-rounded">× {item.data.quantity}</span>}
          <button
            type="button"
            className="button is-small is-ghost"
            aria-label={t('shopping.edit', { text: item.data.text })}
            onClick={startEditing}
          >
            <Pencil size={ICON_SIZE} aria-hidden="true" />
          </button>
          <button
            type="button"
            className="button is-small is-ghost"
            aria-label={t('shopping.remove', { text: item.data.text })}
            disabled={pending}
            onClick={() => void store.remove(item)}
          >
            <Trash2 size={ICON_SIZE} aria-hidden="true" />
          </button>
        </>
      )}
    </li>
  );
});
