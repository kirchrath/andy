import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ShoppingItemDto } from '../api';
import { fakeRootStore, renderApp, SHOPPING_ITEM } from '../test';

type ItemResponse = Awaited<ReturnType<ReturnType<typeof fakeRootStore>['andyShopping']['PUT']>>;

const PATH = '/shopping/item-1';

function response(item: ShoppingItemDto | undefined, status = 200): ItemResponse {
  return { data: item, error: undefined, response: new Response(null, { status }) };
}

async function renderPage(item: ShoppingItemDto | null = SHOPPING_ITEM, shoppingCategories = ['Dairy', 'Fruit']) {
  const fakes = fakeRootStore(undefined, { shoppingItem: item, shoppingCategories });
  const rendered = await renderApp(PATH, { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

async function renderLoaded(item: ShoppingItemDto = SHOPPING_ITEM) {
  const rendered = await renderPage(item);
  await screen.findByRole('heading', { level: 1, name: item.data.name });
  return rendered;
}

describe('ShoppingItemDetailPage', () => {
  it('that opening an item should result into its data, status and details', async () => {
    // when
    const { andyShopping } = await renderLoaded();

    // then
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items/{id}', { params: { path: { id: 'item-1' } } });
    expect(screen.getByText('Einkauf & Haushalt', { selector: '.element-back span' }).closest('a')).toHaveAttribute(
      'href',
      '/shopping',
    );
    expect(screen.getByText('Offen', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.getByText(/Version 3/)).toBeInTheDocument();
    expect(screen.getByLabelText('Artikel')).toHaveValue('Milk');
    expect(screen.getByLabelText('Menge')).toHaveValue('2');
    expect(screen.getByLabelText('Einheit')).toHaveValue('l');
    expect(screen.getByLabelText('Kategorie')).toHaveValue('Dairy');
    expect(screen.getByLabelText('Notiz')).toHaveValue('organic');
    expect(screen.getByText('Bereich: Privat')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Gekauft' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Entfernen' })).toBeInTheDocument();
    expect(document.querySelectorAll('#shopping-item-categories option')).toHaveLength(2);
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    const saved: ShoppingItemDto = {
      data: { ...SHOPPING_ITEM.data, name: 'Oat drink', edited: true },
      audit: { ...SHOPPING_ITEM.audit, version: 4 },
    };
    andyShopping.PUT.mockResolvedValueOnce(response(saved));

    // when
    await userEvent.clear(screen.getByLabelText('Artikel'));
    await userEvent.type(screen.getByLabelText('Artikel'), '  Oat drink ');
    await userEvent.clear(screen.getByLabelText('Menge'));
    await userEvent.type(screen.getByLabelText('Menge'), '1,5');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyShopping.PUT).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'item-1' } },
      body: { name: 'Oat drink', quantity: 1.5, unit: 'l', category: 'Dairy', note: 'organic', version: 3 },
    });
    expect(await screen.findByRole('heading', { level: 1, name: 'Oat drink' })).toBeInTheDocument();
    expect(
      screen.getByText('Bearbeitet: Neue Analyse-Ergebnisse überschreiben deine Änderungen nicht mehr.'),
    ).toBeInTheDocument();
  });

  it('that removing the optional fields should result into an update without them', async () => {
    // given
    const { andyShopping } = await renderLoaded();

    // when
    await userEvent.clear(screen.getByLabelText('Menge'));
    await userEvent.clear(screen.getByLabelText('Einheit'));
    await userEvent.clear(screen.getByLabelText('Kategorie'));
    await userEvent.clear(screen.getByLabelText('Notiz'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyShopping.PUT).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'item-1' } },
      body: { name: 'Milk', version: 3 },
    });
  });

  it('that an item without optional fields should result into empty fields that discarding restores', async () => {
    // given
    const bare = { ...SHOPPING_ITEM.data };
    delete bare.quantity;
    delete bare.unit;
    delete bare.category;
    delete bare.note;
    await renderLoaded({ ...SHOPPING_ITEM, data: bare });

    // then
    expect(screen.getByLabelText('Menge')).toHaveValue('');
    expect(screen.getByLabelText('Kategorie')).toHaveValue('');

    // when
    await userEvent.type(screen.getByLabelText('Menge'), '3');
    await userEvent.type(screen.getByLabelText('Einheit'), 'kg');
    await userEvent.type(screen.getByLabelText('Kategorie'), 'Tea');
    await userEvent.type(screen.getByLabelText('Notiz'), 'green');
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Menge')).toHaveValue('');
    expect(screen.getByLabelText('Einheit')).toHaveValue('');
    expect(screen.getByLabelText('Kategorie')).toHaveValue('');
    expect(screen.getByLabelText('Notiz')).toHaveValue('');
  });

  it('that an item of a project should keep the project when it is saved', async () => {
    // given
    const { andyShopping } = await renderLoaded({
      ...SHOPPING_ITEM,
      data: { ...SHOPPING_ITEM.data, projectId: 'move' },
    });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyShopping.PUT).toHaveBeenCalledWith(
      '/shopping-items/{id}',
      expect.objectContaining({ body: expect.objectContaining({ projectId: 'move' }) as unknown }),
    );
  });

  it('that saving without a name or with a wrong quantity should result into hints and no update', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    await userEvent.clear(screen.getByLabelText('Artikel'));
    await userEvent.clear(screen.getByLabelText('Menge'));
    await userEvent.type(screen.getByLabelText('Menge'), 'much');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib einen Artikel ein.')).toBeInTheDocument();
    expect(screen.getByText('Bitte gib eine Menge (0 oder mehr) als Zahl ein.')).toBeInTheDocument();
    expect(andyShopping.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Artikel'), 'X');
    await userEvent.clear(screen.getByLabelText('Menge'));
    await userEvent.type(screen.getByLabelText('Menge'), '-1');

    // then
    expect(screen.queryByText('Bitte gib einen Artikel ein.')).toBeNull();
    expect(screen.queryByText('Bitte gib eine Menge (0 oder mehr) als Zahl ein.')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Artikel')).toHaveValue('Milk');
    expect(screen.getByLabelText('Menge')).toHaveValue('2');
    expect(screen.queryByText('Bitte gib eine Menge (0 oder mehr) als Zahl ein.')).toBeNull();
  });

  it('that a conflict should result into a hint that reloads the current version', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    andyShopping.PUT.mockResolvedValueOnce(response(undefined, 409));
    await userEvent.type(screen.getByLabelText('Artikel'), ' now');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await screen.findByText('Der Artikel wurde inzwischen geändert.');
    andyShopping.GET.mockResolvedValueOnce(
      response({
        ...SHOPPING_ITEM,
        data: { ...SHOPPING_ITEM.data, name: 'Changed elsewhere' },
        audit: { ...SHOPPING_ITEM.audit, version: 5 },
      }),
    );

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: 'Changed elsewhere' })).toBeInTheDocument();
    expect(screen.queryByText('Der Artikel wurde inzwischen geändert.')).toBeNull();
  });

  it.each([
    [400, 'Andy konnte die Änderungen nicht annehmen. Prüfe die Eingaben und versuche es erneut.'],
    [500, 'Speichern fehlgeschlagen. Deine Eingaben bleiben erhalten – versuche es gleich noch einmal.'],
  ])('that a status %i while saving should result into an error and kept input', async (status, message) => {
    // given
    const { andyShopping } = await renderLoaded();
    andyShopping.PUT.mockResolvedValueOnce(response(undefined, status));
    await userEvent.type(screen.getByLabelText('Artikel'), ' now');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(screen.getByLabelText('Artikel')).toHaveValue('Milk now');
  });

  it('that buying should result into a bought item with its date that can be reopened', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    const bought: ShoppingItemDto = {
      data: { ...SHOPPING_ITEM.data, status: 'BOUGHT', boughtDate: '2026-11-26T14:00:00Z' },
      audit: { ...SHOPPING_ITEM.audit, version: 4 },
    };
    andyShopping.POST.mockResolvedValueOnce(response(bought));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Gekauft' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/buy', {
      params: { path: { id: 'item-1' } },
    });
    expect(await screen.findByRole('button', { name: 'Wieder auf die Liste' })).toBeInTheDocument();
    expect(screen.getByText('Gekauft', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.getByText(/gekauft 26\.11\.2026/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Wieder auf die Liste' }));

    // then
    expect(andyShopping.POST).toHaveBeenLastCalledWith('/shopping-items/{id}/reopen', {
      params: { path: { id: 'item-1' } },
    });
  });

  it('that removing should result into a removed item without a remove button', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    const removed: ShoppingItemDto = {
      data: { ...SHOPPING_ITEM.data, status: 'REMOVED' },
      audit: { ...SHOPPING_ITEM.audit, version: 4 },
    };
    andyShopping.POST.mockResolvedValueOnce(response(removed));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Entfernen' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/remove', {
      params: { path: { id: 'item-1' } },
    });
    expect(await screen.findByText('Entfernt', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Entfernen' })).toBeNull();
  });

  it('that a failed status change should result into an error', async () => {
    // given
    const { andyShopping } = await renderLoaded();
    andyShopping.POST.mockResolvedValueOnce(response(undefined, 500));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Gekauft' }));

    // then
    expect(
      await screen.findByText('Der Status konnte nicht geändert werden. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
  });

  it('that an unknown item should result into a not found hint', async () => {
    // when
    await renderPage(null);

    // then
    expect(await screen.findByRole('heading', { name: 'Artikel nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyShopping.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp(PATH, { rootStore: fakes.rootStore });
    const alert = await screen.findByRole('alert');
    const message = within(alert).getByText('Der Artikel konnte nicht geladen werden.');

    // when
    await userEvent.click(within(alert).getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: 'Milk' })).toBeInTheDocument();
    expect(message).not.toBeInTheDocument();
  });

  it('that loading should result into a progress bar', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyShopping.GET.mockReturnValueOnce(new Promise(() => undefined));

    // when
    await renderApp(PATH, { rootStore: fakes.rootStore });

    // then
    expect(screen.getByRole('progressbar')).toBeInTheDocument();
  });
});
