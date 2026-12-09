import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { fakeRootStore, renderApp, SHOPPING_ITEM, SHOPPING_ITEM_CHECKED } from '../test';

async function renderPage(items = [SHOPPING_ITEM, SHOPPING_ITEM_CHECKED]) {
  const fakes = fakeRootStore(undefined, { shoppingList: { items } });
  const rendered = await renderApp('/shopping', { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

describe('ShoppingPage', () => {
  it('that opening the page should result into the open and the checked items', async () => {
    // when
    await renderPage();

    // then
    const open = await screen.findByRole('list', { name: 'Zu kaufen' });
    expect(within(open).getByText('Milk')).toBeInTheDocument();
    expect(within(open).getByText('× 2')).toBeInTheDocument();
    const checked = screen.getByRole('list', { name: 'Abgehakt' });
    expect(within(checked).getByText('Bread')).toBeInTheDocument();
    expect(within(checked).queryByText(/×/)).toBeNull();
  });

  it('that an empty list should result into a hint and no checked section', async () => {
    // when
    await renderPage([]);

    // then
    expect(await screen.findByText('Der Einkaufszettel ist leer.')).toBeInTheDocument();
    expect(screen.queryByText('Abgehakt')).toBeNull();
  });

  it('that adding an item should result into a request and an empty form', async () => {
    // given
    const { andyShopping } = await renderPage();
    await userEvent.type(screen.getByRole('textbox', { name: 'Was fehlt?' }), '  Eggs ');
    await userEvent.clear(screen.getByRole('spinbutton', { name: 'Menge' }));
    await userEvent.type(screen.getByRole('spinbutton', { name: 'Menge' }), '1500');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { text: 'Eggs', quantity: 999 } });
    await waitFor(() => {
      expect(screen.getByRole('textbox', { name: 'Was fehlt?' })).toHaveValue('');
    });
    expect(screen.getByRole('spinbutton', { name: 'Menge' })).toHaveValue(1);
  });

  it('that an unreadable quantity should result into a quantity of one', async () => {
    // given
    const { andyShopping } = await renderPage();
    await userEvent.type(screen.getByRole('textbox', { name: 'Was fehlt?' }), 'Eggs');
    await userEvent.clear(screen.getByRole('spinbutton', { name: 'Menge' }));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { text: 'Eggs', quantity: 1 } });
  });

  it('that an empty text should result into a hint and no request, and typing should remove the hint', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(screen.getByText('Bitte gib einen Text ein.')).toBeInTheDocument();
    expect(andyShopping.POST).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByRole('textbox', { name: 'Was fehlt?' }), 'E');

    // then
    expect(screen.queryByText('Bitte gib einen Text ein.')).toBeNull();
  });

  it('that a refused item should result into a message and a kept text', async () => {
    // given
    const { andyShopping } = await renderPage();
    andyShopping.POST.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 400 }),
    });
    await userEvent.type(screen.getByRole('textbox', { name: 'Was fehlt?' }), 'Eggs');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hinzufügen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Der Posten wurde nicht angenommen');
    expect(screen.getByRole('textbox', { name: 'Was fehlt?' })).toHaveValue('Eggs');
  });

  it('that checking and unchecking should result into the matching requests', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Milk abhaken' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Bread wieder öffnen' }));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/check', { params: { path: { id: 'milk' } } });
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/uncheck', {
      params: { path: { id: 'bread' } },
    });
  });

  it('that editing an item should result into a save with the new text and quantity', async () => {
    // given
    const { andyShopping } = await renderPage();
    await userEvent.click(await screen.findByRole('button', { name: 'Milk bearbeiten' }));

    // when
    await userEvent.clear(screen.getAllByRole('textbox', { name: 'Was fehlt?' })[1] as HTMLElement);
    await userEvent.type(screen.getAllByRole('textbox', { name: 'Was fehlt?' })[1] as HTMLElement, 'Oat milk');
    await userEvent.clear(screen.getAllByRole('spinbutton', { name: 'Menge' })[1] as HTMLElement);
    await userEvent.type(screen.getAllByRole('spinbutton', { name: 'Menge' })[1] as HTMLElement, '3');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyShopping.PUT).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'milk' } },
      body: { text: 'Oat milk', quantity: 3, version: 1 },
    });
    await waitFor(() => {
      expect(screen.queryByRole('button', { name: 'Speichern' })).toBeNull();
    });
  });

  it('that an empty text or a conflict while editing should keep the form open', async () => {
    // given
    const { andyShopping } = await renderPage();
    await userEvent.click(await screen.findByRole('button', { name: 'Milk bearbeiten' }));
    const field = screen.getAllByRole('textbox', { name: 'Was fehlt?' })[1] as HTMLElement;

    // when
    await userEvent.clear(field);
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyShopping.PUT).not.toHaveBeenCalled();

    // given
    andyShopping.PUT.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 409 }),
    });
    await userEvent.type(field, 'Milk');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('inzwischen geändert');
    expect(screen.getByRole('button', { name: 'Speichern' })).toBeInTheDocument();
  });

  it('that cancelling an edit should result into the unchanged item', async () => {
    // given
    await renderPage();
    await userEvent.click(await screen.findByRole('button', { name: 'Milk bearbeiten' }));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    // then
    expect(screen.getByText('Milk')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Speichern' })).toBeNull();
  });

  it('that deleting an item and removing the checked ones should result into the matching requests', async () => {
    // given
    const { andyShopping } = await renderPage();

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Milk löschen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Abgehakte entfernen' }));

    // then
    expect(andyShopping.DELETE).toHaveBeenCalledWith('/shopping-items/{id}', { params: { path: { id: 'milk' } } });
    expect(andyShopping.DELETE).toHaveBeenCalledWith('/shopping-items/checked');
  });

  it('that a failed list should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyShopping.GET.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await renderApp('/shopping', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(fakes.andyShopping.GET).toHaveBeenCalledTimes(2);
  });

  it('that an interrupted live connection should result into a hint and leaving into a closed connection', async () => {
    // given
    const { shoppingPush, router } = await renderPage();

    // when
    act(() => {
      shoppingPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByRole('status')).toHaveTextContent('Live-Aktualisierung unterbrochen');

    // when
    await act(() => router.navigate('/tasks'));

    // then
    expect(shoppingPush.close).toHaveBeenCalledTimes(1);
  });
});
