import { Check, ChevronLeft, RotateCcw, Trash2 } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import type { ShoppingItemDto } from '../api';
import { PATHS, ID_PARAMETER } from '../navigation';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';
import { formatDateTime } from './taskDates';
import { LifeAreaDetail } from './LifeArea';
import { ProjectOrigin } from './ProjectTag';
import { ProjectSelect } from './ProjectSelect';

const MAX_NAME_LENGTH = 500;
const MAX_UNIT_LENGTH = 50;
const MAX_CATEGORY_LENGTH = 200;
const MAX_NOTE_LENGTH = 2000;
const ICON_SIZE = 16;
const IDS = {
  name: 'shopping-item-name',
  nameHelp: 'shopping-item-name-help',
  quantity: 'shopping-item-quantity',
  quantityHelp: 'shopping-item-quantity-help',
  unit: 'shopping-item-unit',
  category: 'shopping-item-category',
  categories: 'shopping-item-categories',
  note: 'shopping-item-note',
} as const;

export const ShoppingItemDetailPage = observer(function ShoppingItemDetailPage() {
  const { t } = useTranslation();
  const { shoppingItemStore: store, shoppingListStore } = useStores();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    void store.load(id);
    // The categories in use are the suggestions of the category field.
    void shoppingListStore.loadInitial();
  }, [store, shoppingListStore, id]);

  const item = store.id === id ? store.item : null;

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={PATHS.shopping}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('shoppingDetail.back')}</span>
      </Link>
      {item === null ? (
        <ItemLoadMessage />
      ) : (
        // A new version (saved, bought, removed or reloaded) resets the form to the stored state.
        <ItemDetail key={item.audit.version} item={item} />
      )}
    </section>
  );
});

const ItemLoadMessage = observer(function ItemLoadMessage() {
  const { t } = useTranslation();
  const { shoppingItemStore: store } = useStores();

  if (store.loadState === 'notFound') {
    return (
      <div className="box">
        <h1 className="title is-4">{t('shoppingDetail.notFound')}</h1>
        <p className="has-text-grey">{t('shoppingDetail.notFoundText')}</p>
      </div>
    );
  }
  if (store.loadState === 'failed') {
    return (
      <div className="notification is-danger is-light" role="alert">
        <p>{t('shoppingDetail.loadError')}</p>
        <button type="button" className="button is-small" onClick={() => void store.reload()}>
          {t('shoppingDetail.retry')}
        </button>
      </div>
    );
  }
  return <progress className="progress is-small is-primary" aria-label={t('shoppingDetail.formLabel')} />;
});

const ItemDetail = observer(function ItemDetail({ item }: { item: ShoppingItemDto }) {
  const { t, i18n } = useTranslation();
  const { shoppingItemStore: store } = useStores();
  const { data, audit } = item;
  const changing = store.statusChanging ? 'button is-primary is-outlined is-loading' : 'button is-primary is-outlined';

  return (
    <>
      <div className="element-heading">
        <h1 className="title">{data.name}</h1>
        <div className="buttons">
          {data.status === 'OPEN' ? (
            <button type="button" className={changing} onClick={() => void store.buy()}>
              <Check size={ICON_SIZE} aria-hidden="true" />
              <span>{t('shoppingDetail.buy')}</span>
            </button>
          ) : (
            <button type="button" className={changing} onClick={() => void store.reopen()}>
              <RotateCcw size={ICON_SIZE} aria-hidden="true" />
              <span>{t('shoppingDetail.reopen')}</span>
            </button>
          )}
          {data.status !== 'REMOVED' && (
            <button type="button" className="button is-outlined" onClick={() => void store.remove()}>
              <Trash2 size={ICON_SIZE} aria-hidden="true" />
              <span>{t('shoppingDetail.remove')}</span>
            </button>
          )}
        </div>
      </div>
      <p className="element-meta-line is-size-7 has-text-grey">
        <span className={data.status === 'OPEN' ? 'tag is-rounded is-success is-light' : 'tag is-rounded'}>
          {t(`shoppingDetail.status.${data.status}`)}
        </span>
        <span>
          {t('shoppingDetail.version', { version: audit.version })} · {t('shoppingDetail.changed')}{' '}
          <RelativeTime dateTime={audit.lastModifiedDate} locale={i18n.language} />
        </span>
      </p>
      {store.statusError && (
        <p className="notification is-danger is-light" role="alert">
          {t('shoppingDetail.statusFailed')}
        </p>
      )}
      {store.saveError === 'conflict' && (
        <div className="notification is-link is-light element-conflict" role="alert">
          <div>
            <p className="has-text-weight-semibold">{t('shoppingDetail.conflict')}</p>
            <p className="is-size-7">{t('shoppingDetail.conflictText')}</p>
          </div>
          <button type="button" className="button is-small is-link is-outlined" onClick={() => void store.reload()}>
            {t('shoppingDetail.reload')}
          </button>
        </div>
      )}
      <ItemForm item={item} />
      <section className="box" aria-labelledby="shopping-item-info-title">
        <h2 id="shopping-item-info-title" className="title is-6">
          {t('shoppingDetail.info')}
        </h2>
        <LifeAreaDetail area={data.area} />
        <ProjectOrigin projectId={data.projectId} />
        <p className="is-size-7 has-text-grey">
          {t(data.edited ? 'shoppingDetail.editedHint' : 'shoppingDetail.uneditedHint')}
        </p>
        <p className="is-size-7 has-text-grey">
          {t('shoppingDetail.created', { date: formatDateTime(audit.createdDate, i18n.language) })} ·{' '}
          {t('shoppingDetail.modified', { date: formatDateTime(audit.lastModifiedDate, i18n.language) })}
          {data.boughtDate !== undefined &&
            ` · ${t('shoppingDetail.bought', { date: formatDateTime(data.boughtDate, i18n.language) })}`}
        </p>
      </section>
    </>
  );
});

const ItemForm = observer(function ItemForm({ item }: { item: ShoppingItemDto }) {
  const { t } = useTranslation();
  const { shoppingItemStore: store, shoppingListStore } = useStores();
  const { data } = item;
  const [name, setName] = useState(data.name);
  const [quantity, setQuantity] = useState(data.quantity === undefined ? '' : String(data.quantity));
  const [unit, setUnit] = useState(data.unit ?? '');
  const [category, setCategory] = useState(data.category ?? '');
  const [note, setNote] = useState(data.note ?? '');
  const [projectId, setProjectId] = useState(data.projectId);
  const [nameMissing, setNameMissing] = useState(false);
  const [quantityInvalid, setQuantityInvalid] = useState(false);

  const discard = () => {
    setName(data.name);
    setQuantity(data.quantity === undefined ? '' : String(data.quantity));
    setUnit(data.unit ?? '');
    setCategory(data.category ?? '');
    setNote(data.note ?? '');
    setProjectId(data.projectId);
    setNameMissing(false);
    setQuantityInvalid(false);
  };

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    const parsedQuantity = Number(quantity.replace(',', '.'));
    const invalid = quantity.trim() !== '' && (!Number.isFinite(parsedQuantity) || parsedQuantity < 0);
    setNameMissing(trimmedName === '');
    setQuantityInvalid(invalid);
    if (trimmedName === '' || invalid) {
      return;
    }
    const trimmedUnit = unit.trim();
    const trimmedCategory = category.trim();
    const trimmedNote = note.trim();
    await store.save({
      name: trimmedName,
      ...(quantity.trim() === '' ? {} : { quantity: parsedQuantity }),
      ...(trimmedUnit === '' ? {} : { unit: trimmedUnit }),
      ...(trimmedCategory === '' ? {} : { category: trimmedCategory }),
      ...(trimmedNote === '' ? {} : { note: trimmedNote }),
      ...(projectId === undefined ? {} : { projectId }),
    });
  };

  return (
    <form className="box" aria-label={t('shoppingDetail.formLabel')} noValidate onSubmit={(event) => void save(event)}>
      <div className="field">
        <label className="label" htmlFor={IDS.name}>
          {t('shoppingDetail.nameLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.name}
            className={nameMissing ? 'input is-danger' : 'input'}
            value={name}
            maxLength={MAX_NAME_LENGTH}
            aria-invalid={nameMissing}
            aria-describedby={IDS.nameHelp}
            onChange={(event) => {
              setName(event.target.value);
              setNameMissing(false);
            }}
          />
        </div>
        {nameMissing && (
          <p id={IDS.nameHelp} className="help is-danger">
            {t('shoppingDetail.nameMissing')}
          </p>
        )}
      </div>
      <div className="columns is-mobile is-multiline">
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.quantity}>
            {t('shoppingDetail.quantityLabel')}
          </label>
          <input
            id={IDS.quantity}
            className={quantityInvalid ? 'input is-danger' : 'input'}
            inputMode="decimal"
            value={quantity}
            aria-invalid={quantityInvalid}
            aria-describedby={IDS.quantityHelp}
            onChange={(event) => {
              setQuantity(event.target.value);
              setQuantityInvalid(false);
            }}
          />
          {quantityInvalid && (
            <p id={IDS.quantityHelp} className="help is-danger">
              {t('shoppingDetail.quantityInvalid')}
            </p>
          )}
        </div>
        <div className="column is-full-mobile">
          <label className="label" htmlFor={IDS.unit}>
            {t('shoppingDetail.unitLabel')}
          </label>
          <input
            id={IDS.unit}
            className="input"
            value={unit}
            maxLength={MAX_UNIT_LENGTH}
            onChange={(event) => {
              setUnit(event.target.value);
            }}
          />
        </div>
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.category}>
          {t('shoppingDetail.categoryLabel')}
        </label>
        <div className="control">
          <input
            id={IDS.category}
            className="input"
            list={IDS.categories}
            value={category}
            maxLength={MAX_CATEGORY_LENGTH}
            onChange={(event) => {
              setCategory(event.target.value);
            }}
          />
          <datalist id={IDS.categories}>
            {shoppingListStore.categories.map((known) => (
              <option key={known} value={known} />
            ))}
          </datalist>
        </div>
      </div>
      <div className="field">
        <label className="label" htmlFor={IDS.note}>
          {t('shoppingDetail.noteLabel')}
        </label>
        <div className="control">
          <textarea
            id={IDS.note}
            className="textarea"
            rows={2}
            value={note}
            maxLength={MAX_NOTE_LENGTH}
            onChange={(event) => {
              setNote(event.target.value);
            }}
          />
        </div>
      </div>
      <ProjectSelect
        id="shopping-item-project"
        label={t('projects.fieldLabel')}
        area={data.area}
        value={projectId}
        onChange={setProjectId}
        help={t('projects.editHint')}
      />
      {store.saveError === 'invalid' && (
        <p className="notification is-danger is-light" role="alert">
          {t('shoppingDetail.invalid')}
        </p>
      )}
      {store.saveError === 'failed' && (
        <p className="notification is-danger is-light" role="alert">
          {t('shoppingDetail.saveFailed')}
        </p>
      )}
      <div className="buttons is-right">
        <button type="button" className="button" onClick={discard}>
          {t('shoppingDetail.discard')}
        </button>
        <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('shoppingDetail.save')}
        </button>
      </div>
    </form>
  );
});
