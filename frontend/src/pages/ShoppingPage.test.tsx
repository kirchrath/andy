import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ShoppingItemListDto, ShoppingItemListItemDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

function item(id: string, name: string, extra: Partial<ShoppingItemListItemDto> = {}): ShoppingItemListItemDto {
  return { id, area: 'PERSONAL', name, status: 'OPEN', edited: false, ...extra };
}

const LIST: ShoppingItemListDto = {
  totalCount: 4,
  items: [
    item('milk', 'Milk', { category: 'Dairy', quantity: 2, unit: 'l', note: 'organic', projectId: 'move' }),
    item('cheese', 'Cheese', { category: 'Dairy', status: 'BOUGHT', edited: true }),
    item('apple', 'Apple', { category: 'Fruit', quantity: 6 }),
    item('batteries', 'Batteries'),
  ],
};

async function renderPage(shoppingList: ShoppingItemListDto = LIST, shoppingCategories = ['Dairy', 'Fruit']) {
  const fakes = fakeRootStore(undefined, { shoppingList, shoppingCategories });
  const rendered = await renderApp('/shopping', { rootStore: fakes.rootStore });
  await screen.findByText('Milk');
  return { ...fakes, ...rendered };
}

function entry(name: string): HTMLElement {
  const found = screen.getByText(name).closest('li');
  if (found === null) {
    throw new Error(`no entry for ${name}`);
  }
  return found;
}

describe('ShoppingPage', () => {
  it('that opening the page should result into the items by category with amounts and counts', async () => {
    // when
    const { andyShopping } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Einkauf & Haushalt' })).toBeInTheDocument();
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items', { params: { query: {} } });
    expect(screen.getAllByRole('heading', { level: 2 }).map((heading) => heading.textContent)).toEqual([
      'Dairy',
      'Fruit',
      'Ohne Kategorie',
    ]);
    expect(screen.getByText('3 offen · 1 gekauft').tagName).toBe('SPAN');
    expect(within(entry('Milk')).getByText('2 l')).toBeInTheDocument();
    expect(within(entry('Milk')).getByText('organic')).toBeInTheDocument();
    expect(within(entry('Apple')).getByText('6')).toBeInTheDocument();
    expect(within(entry('Cheese')).getByText('· bearbeitet')).toBeInTheDocument();
    expect(entry('Cheese')).toHaveClass('is-done');
    expect(within(entry('Milk')).getByRole('link')).toHaveAttribute('href', '/shopping/milk');
  });

  it('that ticking an item should result into buying it and reopening a bought one', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Milk als gekauft markieren' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Cheese wieder auf die Liste' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/buy', { params: { path: { id: 'milk' } } });
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/reopen', {
      params: { path: { id: 'cheese' } },
    });
  });

  it('that adding an item should result into a request and an emptied form that keeps the category', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.type(screen.getByLabelText('Artikel'), '  Tea ');
    await userEvent.type(screen.getByLabelText('Menge'), '1,5');
    await userEvent.type(screen.getByLabelText('Einheit'), 'kg');
    await userEvent.type(screen.getByLabelText('Kategorie'), 'Drinks');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    await waitFor(() => {
      expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', {
        body: { area: 'PERSONAL', name: 'Tea', quantity: 1.5, unit: 'kg', category: 'Drinks' },
      });
    });
    await waitFor(() => {
      expect(screen.getByLabelText('Artikel')).toHaveValue('');
    });
    expect(screen.getByLabelText('Menge')).toHaveValue('');
    expect(screen.getByLabelText('Einheit')).toHaveValue('');
    expect(screen.getByLabelText('Kategorie')).toHaveValue('Drinks');
    expect(document.querySelectorAll('#shopping-categories option')).toHaveLength(2);
  });

  it('that adding just a name should result into a request without the optional fields', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.type(screen.getByLabelText('Artikel'), 'Salt');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    await waitFor(() => {
      expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { area: 'PERSONAL', name: 'Salt' } });
    });
  });

  it('that adding without a name or with a wrong quantity should result into hints and no request', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(screen.getByText('Bitte gib einen Artikel ein.')).toBeInTheDocument();

    // when
    await userEvent.type(screen.getByLabelText('Artikel'), 'Tea');
    await userEvent.type(screen.getByLabelText('Menge'), 'much');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(screen.queryByText('Bitte gib einen Artikel ein.')).toBeNull();
    expect(screen.getByText('Bitte gib eine Menge (0 oder mehr) als Zahl ein.')).toBeInTheDocument();
    expect(andyShopping.POST).not.toHaveBeenCalled();

    // when
    await userEvent.clear(screen.getByLabelText('Menge'));
    await userEvent.type(screen.getByLabelText('Menge'), '-1');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(screen.getByText('Bitte gib eine Menge (0 oder mehr) als Zahl ein.')).toBeInTheDocument();
    expect(andyShopping.POST).not.toHaveBeenCalled();
  });

  it('that a failed adding should result into an error and a kept form', async () => {
    // given
    const { andyShopping } = await renderPage();
    andyShopping.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await userEvent.type(screen.getByLabelText('Artikel'), 'Tea');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(await screen.findByText('Das hat nicht geklappt. Versuche es gleich noch einmal.')).toBeInTheDocument();
    expect(screen.getByLabelText('Artikel')).toHaveValue('Tea');
  });

  it('that the area select should appear with several visible areas and be used for new items', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Lebensbereich des Artikels' }), 'WORK');
    await userEvent.type(screen.getByLabelText('Artikel'), 'Paper');
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    await waitFor(() => {
      expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { area: 'WORK', name: 'Paper' } });
    });
  });

  it('that removing the bought items should result into a request and a disabled button without bought items', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Gekaufte entfernen' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/remove-bought', { params: { query: {} } });
  });

  it('that a list without bought items should result into a disabled remove button', async () => {
    // when
    await renderPage({ items: [item('milk', 'Milk')], totalCount: 1 });

    // then
    expect(screen.getByRole('button', { name: 'Gekaufte entfernen' })).toBeDisabled();
  });

  it('that no items should result into a hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { shoppingList: { items: [], totalCount: 0 } });

    // when
    await renderApp('/shopping', { rootStore: fakes.rootStore });

    // then
    expect(
      await screen.findByText('Die Liste ist leer. Artikel entstehen aus der Schnelleingabe oder hier.'),
    ).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyShopping.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/shopping', { rootStore: fakes.rootStore });
    const message = await screen.findByText('Die Einkaufsliste konnte nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    await waitFor(() => {
      expect(message).not.toBeInTheDocument();
    });
  });

  it('that an interrupted live connection should result into a hint and leaving into a closed connection', async () => {
    // given
    const { shoppingPush, unmount } = await renderPage();

    // when
    act(() => {
      shoppingPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByText('Live-Aktualisierung unterbrochen – Andy verbindet sich neu.')).toBeInTheDocument();

    // when
    unmount();

    // then
    await waitFor(() => {
      expect(shoppingPush.close).toHaveBeenCalledTimes(1);
    });
  });
});
