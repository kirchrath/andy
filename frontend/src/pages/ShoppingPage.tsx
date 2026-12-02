import { Check, ChevronRight, Plus, Trash2 } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { ShoppingItemListItemDto } from '../api';
import { shoppingItemPath } from '../navigation';
import { useStores } from '../stores';
import { LifeAreaIcon } from './LifeArea';
import { ProjectFilter } from './ProjectFilter';
import { ProjectTag } from './ProjectTag';

const ICON_SIZE = 14;
const CHEVRON_SIZE = 18;
const CATEGORIES_LIST_ID = 'shopping-categories';

/** "Einkauf & Haushalt": the shopping list by category, with a form to add items. */
export const ShoppingPage = observer(function ShoppingPage() {
  const { t } = useTranslation();
  const { shoppingListStore: store } = useStores();

  useEffect(() => {
    void store.loadInitial();
    store.connect();
    return () => {
      void store.disconnect();
    };
  }, [store]);

  return (
    <section className="page is-wide">
      <h1 className="title">{t('navigation.shopping')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('shopping.lead')}</p>
      <AddItemForm />
      <div className="element-list-toolbar">
        <ProjectFilter value={store.project} onChange={(project) => void store.changeProject(project)} />
        <span className="is-size-7 has-text-grey">
          {t('shopping.count', { open: store.openCount, bought: store.boughtCount })}
        </span>
        <button
          type="button"
          className="button is-small"
          disabled={store.boughtCount === 0}
          onClick={() => void store.removeBought()}
        >
          <Trash2 size={ICON_SIZE} aria-hidden="true" />
          <span>{t('shopping.removeBought')}</span>
        </button>
      </div>
      <section className="box shopping-list" aria-label={t('navigation.shopping')}>
        {store.connection === 'disconnected' && (
          <p className="notification is-warning is-light is-size-7" role="status">
            {t('shopping.liveInterrupted')}
          </p>
        )}
        {store.actionError && (
          <p className="notification is-danger is-light" role="alert">
            {t('shopping.actionFailed')}
          </p>
        )}
        {store.loadError && (
          <div className="notification is-danger is-light" role="alert">
            <p>{t('shopping.loadError')}</p>
            <button type="button" className="button is-small" onClick={() => void store.refresh()}>
              {t('shopping.retry')}
            </button>
          </div>
        )}
        {store.items.length === 0 && !store.loading && !store.loadError && (
          <p className="has-text-grey">{t('shopping.empty')}</p>
        )}
        {store.groups.map((group) => (
          <section key={group.category ?? ''} className="shopping-group">
            <h2 className="title is-6 has-text-grey">{group.category ?? t('shopping.uncategorized')}</h2>
            <ul className="shopping-items">
              {group.items.map((item) => (
                <ShoppingListEntry key={item.id} item={item} />
              ))}
            </ul>
          </section>
        ))}
      </section>
    </section>
  );
});

const AddItemForm = observer(function AddItemForm() {
  const { t } = useTranslation();
  const { shoppingListStore: store, lifeAreaStore } = useStores();
  const [name, setName] = useState('');
  const [quantity, setQuantity] = useState('');
  const [unit, setUnit] = useState('');
  const [category, setCategory] = useState('');
  const [area, setArea] = useState(lifeAreaStore.inputArea);
  const [nameMissing, setNameMissing] = useState(false);
  const [quantityInvalid, setQuantityInvalid] = useState(false);

  const add = async (event: SyntheticEvent) => {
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
    const added = await store.add({
      area,
      name: trimmedName,
      ...(quantity.trim() === '' ? {} : { quantity: parsedQuantity }),
      ...(trimmedUnit === '' ? {} : { unit: trimmedUnit }),
      ...(trimmedCategory === '' ? {} : { category: trimmedCategory }),
    });
    if (added) {
      setName('');
      setQuantity('');
      setUnit('');
    }
  };

  return (
    <form
      className="box shopping-add"
      aria-label={t('shopping.addLabel')}
      noValidate
      onSubmit={(event) => void add(event)}
    >
      <div className="columns is-mobile is-multiline">
        <div className="column is-full-mobile is-4">
          <label className="label" htmlFor="shopping-name">
            {t('shopping.nameLabel')}
          </label>
          <input
            id="shopping-name"
            className={nameMissing ? 'input is-danger' : 'input'}
            value={name}
            maxLength={500}
            aria-invalid={nameMissing}
            onChange={(event) => {
              setName(event.target.value);
              setNameMissing(false);
            }}
          />
          {nameMissing && <p className="help is-danger">{t('shopping.nameMissing')}</p>}
        </div>
        <div className="column is-3-mobile is-2">
          <label className="label" htmlFor="shopping-quantity">
            {t('shopping.quantityLabel')}
          </label>
          <input
            id="shopping-quantity"
            className={quantityInvalid ? 'input is-danger' : 'input'}
            inputMode="decimal"
            value={quantity}
            aria-invalid={quantityInvalid}
            onChange={(event) => {
              setQuantity(event.target.value);
              setQuantityInvalid(false);
            }}
          />
          {quantityInvalid && <p className="help is-danger">{t('shopping.quantityInvalid')}</p>}
        </div>
        <div className="column is-3-mobile is-2">
          <label className="label" htmlFor="shopping-unit">
            {t('shopping.unitLabel')}
          </label>
          <input
            id="shopping-unit"
            className="input"
            value={unit}
            maxLength={50}
            onChange={(event) => {
              setUnit(event.target.value);
            }}
          />
        </div>
        <div className="column is-6-mobile is-4">
          <label className="label" htmlFor="shopping-category">
            {t('shopping.categoryLabel')}
          </label>
          <input
            id="shopping-category"
            className="input"
            list={CATEGORIES_LIST_ID}
            value={category}
            maxLength={200}
            onChange={(event) => {
              setCategory(event.target.value);
            }}
          />
          <datalist id={CATEGORIES_LIST_ID}>
            {store.categories.map((known) => (
              <option key={known} value={known} />
            ))}
          </datalist>
        </div>
      </div>
      <div className="shopping-add-actions">
        {lifeAreaStore.choosable && (
          <div className="select is-small">
            <select
              aria-label={t('shopping.areaLabel')}
              value={area}
              onChange={(event) => {
                setArea(event.target.value as typeof area);
              }}
            >
              {lifeAreaStore.visibleAreas.map((visible) => (
                <option key={visible} value={visible}>
                  {t(`lifeArea.${visible}`)}
                </option>
              ))}
            </select>
          </div>
        )}
        <button type="submit" className="button is-primary">
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('shopping.add')}</span>
        </button>
      </div>
    </form>
  );
});

const ShoppingListEntry = observer(function ShoppingListEntry({ item }: { item: ShoppingItemListItemDto }) {
  const { t } = useTranslation();
  const { shoppingListStore: store } = useStores();
  const bought = item.status === 'BOUGHT';
  const amount = [item.quantity, item.unit].filter((part) => part !== undefined).join(' ');

  return (
    <li className={bought ? 'element is-done' : 'element'}>
      <button
        type="button"
        className={store.isPending(item.id) ? 'task-check is-loading' : 'task-check'}
        role="checkbox"
        aria-checked={bought}
        aria-label={t(bought ? 'shopping.reopen' : 'shopping.buy', { name: item.name })}
        disabled={store.isPending(item.id)}
        onClick={() => void store.toggle(item)}
      >
        {bought && <Check size={ICON_SIZE} aria-hidden="true" />}
      </button>
      <Link className="element-link" to={shoppingItemPath(item.id)}>
        <span className="element-body">
          <span className="element-title">{item.name}</span>
          <span className="task-due has-text-grey">
            <LifeAreaIcon area={item.area} />
            {amount !== '' && <span>{amount}</span>}
            {item.note !== undefined && <span>{item.note}</span>}
            {item.edited && <span className="has-text-weight-normal">· {t('shopping.edited')}</span>}
            <ProjectTag projectId={item.projectId} />
          </span>
        </span>
        <ChevronRight className="has-text-grey" size={CHEVRON_SIZE} aria-hidden="true" />
      </Link>
    </li>
  );
});
