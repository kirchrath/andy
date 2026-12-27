import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { InputListDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

const LIST: InputListDto = {
  totalPages: 2,
  totalCount: 12,
  items: [
    {
      id: 'analyzed',
      text: 'Dentist on 1 December at 10, then get the bonus booklet stamped',
      status: 'ANALYZED',
      createdDate: '2026-11-25T10:00:00+01:00',
      createdBy: 'anna',
      waitingForAi: false,
      aiAddressUnknown: false,
      elements: [
        { type: 'TASK', id: 'task-1', title: 'Stamp the booklet' },
        { type: 'APPOINTMENT', id: 'appointment-1', title: 'Dentist' },
        { type: 'NOTE', id: 'note-1', title: 'Bonus booklet' },
        { type: 'SHOPPING', id: 'shopping-1', title: 'Milk' },
        { type: 'CONTRACT', id: 'contract-1', title: 'Internet' },
        { type: 'INVOICE', id: 'invoice-1', title: 'Dentist bill' },
      ],
    },
    {
      id: 'pending',
      text: 'Milk is empty',
      status: 'RECEIVED',
      createdDate: '2026-11-25T10:05:00+01:00',
      createdBy: 'anna',
      waitingForAi: false,
      aiAddressUnknown: false,
      elements: [],
    },
    {
      id: 'queued',
      text: 'Call the plumber',
      status: 'QUEUED',
      createdDate: '2026-11-25T10:06:00+01:00',
      createdBy: 'anna',
      waitingForAi: false,
      aiAddressUnknown: false,
      elements: [],
    },
    {
      id: 'failed',
      text: 'Plant the balcony',
      status: 'FAILED',
      createdDate: '2026-11-24T18:42:00+01:00',
      createdBy: 'anna',
      waitingForAi: false,
      aiAddressUnknown: false,
      elements: [],
    },
  ],
};

async function renderPage(list?: InputListDto) {
  const fakes = fakeRootStore(list);
  const result = await renderApp('/', { rootStore: fakes.rootStore });
  return { ...fakes, ...result, store: fakes.rootStore.inputStore };
}

function entry(entries: HTMLElement[], index: number): HTMLElement {
  const element = entries[index];
  if (element === undefined) {
    throw new Error(`entry ${String(index)} missing`);
  }
  return element;
}

function textField() {
  return screen.getByRole('textbox', { name: 'Eingabe' });
}

describe('QuickInputPage', () => {
  it('that opening the page should result into the recent inputs with their status', async () => {
    // when
    const { inputPush } = await renderPage(LIST);

    // then
    const listSection = await screen.findByRole('region', { name: 'Letzte Eingaben' });
    const entries = within(listSection).getAllByRole('listitem');
    expect(entries).toHaveLength(4);
    expect(within(entry(entries, 0)).getByText('Analysiert')).toBeInTheDocument();
    expect(within(entry(entries, 1)).getByText('Wird analysiert')).toBeInTheDocument();
    expect(within(entry(entries, 2)).getByText('In Warteschlange')).toBeInTheDocument();
    expect(within(entry(entries, 3)).getByText('Fehlgeschlagen')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Mehr laden' })).toBeInTheDocument();
    expect(inputPush.connect).toHaveBeenCalledTimes(1);
  });

  it('that only a received input waiting for the AI should show why it waits', async () => {
    // when
    await renderPage({
      ...LIST,
      items: LIST.items.map((item) => ({ ...item, waitingForAi: item.id === 'pending' || item.id === 'queued' })),
    });

    // then
    const hint = await screen.findByText('Wartet: KI nicht erreichbar');
    expect(hint.closest('li')).toHaveTextContent('Milk is empty');
  });

  it('that an input waiting because of an unknown address should name this reason', async () => {
    // when
    await renderPage({
      ...LIST,
      items: LIST.items.map((item) => ({ ...item, waitingForAi: true, aiAddressUnknown: item.id === 'pending' })),
    });

    // then
    const hint = await screen.findByText('Wartet: Adresse der KI nicht gefunden');
    expect(hint.closest('li')).toHaveTextContent('Milk is empty');
  });

  it('that an analyzed input should show a symbol for each element that links to it', async () => {
    // given
    const { rootStore } = fakeRootStore(LIST);

    // when
    await renderApp('/', { rootStore });

    // then
    const elements = await screen.findByRole('group', { name: 'Gefundene Elemente' });
    expect(within(elements).getByRole('link', { name: 'Aufgabe: Stamp the booklet' })).toHaveAttribute(
      'href',
      '/tasks/task-1',
    );
    expect(within(elements).getByRole('link', { name: 'Termin: Dentist' })).toHaveAttribute(
      'href',
      '/calendar/appointment-1',
    );
    expect(within(elements).getByRole('link', { name: 'Notiz: Bonus booklet' })).toHaveAttribute(
      'href',
      '/notes/note-1',
    );
    expect(within(elements).getByRole('link', { name: 'Einkauf: Milk' })).toHaveAttribute('href', '/shopping');
    expect(within(elements).getByRole('link', { name: 'Vertrag: Internet' })).toHaveAttribute(
      'href',
      '/finance/contracts/contract-1',
    );
    expect(within(elements).getByRole('link', { name: 'Rechnung: Dentist bill' })).toHaveAttribute(
      'href',
      '/finance/invoices/invoice-1',
    );
    expect(screen.getAllByRole('group', { name: 'Gefundene Elemente' })).toHaveLength(1);
  });

  it('that no inputs should result into a hint for the first input', async () => {
    // when
    await renderPage();

    // then
    expect(await screen.findByText('Noch keine Eingaben. Deine erste Eingabe erscheint hier.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Mehr laden' })).not.toBeInTheDocument();
  });

  it('that submitting an input should result into a sent input and a reset form', async () => {
    // given
    const { andyInput } = await renderPage();
    await userEvent.type(textField(), '  Pay the invoice  ');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(andyInput.POST).toHaveBeenCalledWith('/inputs', { body: { text: 'Pay the invoice' } });
    await waitFor(() => {
      expect(textField()).toHaveValue('');
    });
  });

  it('that pressing ctrl and enter should result into a sent input', async () => {
    // given
    const { andyInput } = await renderPage();
    await userEvent.type(textField(), 'Milk is empty');

    // when
    await userEvent.keyboard('{Control>}{Enter}{/Control}');

    // then
    await waitFor(() => {
      expect(andyInput.POST).toHaveBeenCalledWith('/inputs', { body: { text: 'Milk is empty' } });
    });
  });

  it('that pressing enter alone should result into a new line instead of sending', async () => {
    // given
    const { andyInput } = await renderPage();
    await userEvent.type(textField(), 'First line');

    // when
    await userEvent.keyboard('{Enter}');

    // then
    expect(textField()).toHaveValue('First line\n');
    expect(andyInput.POST).not.toHaveBeenCalled();
  });

  it('that submitting an empty text should result into a hint at the field without request', async () => {
    // given
    const { andyInput } = await renderPage();
    await userEvent.type(textField(), '   ');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(screen.getByText('Bitte gib einen Text ein.')).toBeInTheDocument();
    expect(textField()).toHaveAttribute('aria-invalid', 'true');
    expect(andyInput.POST).not.toHaveBeenCalled();
  });

  it('that typing after an empty submission should result into the regular help text', async () => {
    // given
    await renderPage();
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // when
    await userEvent.type(textField(), 'A');

    // then
    expect(screen.getByText('Freitext, höchstens 10.000 Zeichen.')).toBeInTheDocument();
    expect(screen.getByText('1 / 10.000')).toBeInTheDocument();
  });

  it('that a rejected input should result into a hint at the field and a kept text', async () => {
    // given
    const { andyInput } = await renderPage();
    andyInput.POST.mockResolvedValueOnce({
      data: { id: '' },
      error: undefined,
      response: new Response(null, { status: 400 }),
    });
    await userEvent.type(textField(), 'Something');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(
      await screen.findByText('Andy konnte die Eingabe nicht annehmen. Prüfe den Text und versuche es erneut.'),
    ).toBeInTheDocument();
    expect(textField()).toHaveValue('Something');
  });

  it('that a failed submission should result into an error message and a kept text', async () => {
    // given
    const { andyInput } = await renderPage();
    andyInput.POST.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await userEvent.type(textField(), 'Something');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Senden fehlgeschlagen.');
    expect(textField()).toHaveValue('Something');
  });

  it('that loading more should result into another request for older inputs', async () => {
    // given
    const { andyInput } = await renderPage(LIST);

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Mehr laden' }));

    // then
    expect(andyInput.GET).toHaveBeenCalledTimes(2);
  });

  it('that a failed list should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyInput.GET.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await renderApp('/', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(fakes.andyInput.GET).toHaveBeenCalledTimes(2);
    await waitFor(() => {
      expect(screen.queryByText('Die Liste konnte nicht geladen werden.')).not.toBeInTheDocument();
    });
  });

  it('that an interrupted live connection should result into a hint', async () => {
    // given
    const { inputPush } = await renderPage();

    // when
    act(() => {
      inputPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByRole('status')).toHaveTextContent('Live-Aktualisierung unterbrochen');
  });

  it('that leaving the page should result into a closed live connection', async () => {
    // given
    const { inputPush, router } = await renderPage();

    // when
    await act(() => router.navigate('/tasks'));

    // then
    expect(inputPush.close).toHaveBeenCalledTimes(1);
  });

  it('that a failed input should offer to analyze it again and the others not', async () => {
    // given
    const { andyInput } = await renderPage(LIST);
    const failed = (await screen.findByText('Plant the balcony')).closest('li') as HTMLElement;
    const pending = screen.getByText('Milk is empty').closest('li') as HTMLElement;

    // then
    expect(within(pending).queryByRole('button', { name: 'Erneut analysieren' })).not.toBeInTheDocument();

    // when
    await userEvent.click(within(failed).getByRole('button', { name: 'Erneut analysieren' }));

    // then
    await waitFor(() => {
      expect(andyInput.POST).toHaveBeenCalledWith('/inputs/{id}/retry', { params: { path: { id: 'failed' } } });
    });
  });

  it('that a refused retry should result into a message', async () => {
    // given
    const { andyInput } = await renderPage(LIST);
    andyInput.POST.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 409 }),
    });
    const failed = (await screen.findByText('Plant the balcony')).closest('li') as HTMLElement;

    // when
    await userEvent.click(within(failed).getByRole('button', { name: 'Erneut analysieren' }));

    // then
    expect(await screen.findByText('Die Eingabe konnte nicht erneut eingereiht werden.')).toBeInTheDocument();
  });
});
