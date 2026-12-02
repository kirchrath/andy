import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import type { InboundEventListDto } from '../api';
import { STORAGE_KEYS, writePreference } from '../services';
import { fakeRootStore, renderApp } from '../test';

const LIST: InboundEventListDto = {
  totalPages: 2,
  totalCount: 12,
  items: [
    {
      area: 'PERSONAL',
      id: 'appointment',
      source: 'MANUAL',
      text: 'Dentist on 1 December at 10, then get the bonus booklet stamped',
      status: 'ANALYZED',
      createdDate: '2026-11-25T10:00:00+01:00',
      elements: [
        { id: 'e1', type: 'APPOINTMENT' },
        { id: 'e2', type: 'TASK' },
      ],
    },
    {
      area: 'PERSONAL',
      id: 'pending',
      source: 'MANUAL',
      text: 'Milk is empty',
      status: 'RECEIVED',
      createdDate: '2026-11-25T10:05:00+01:00',
      elements: [],
    },
    {
      area: 'PERSONAL',
      id: 'failed',
      source: 'MANUAL',
      text: 'Plant the balcony',
      status: 'FAILED',
      createdDate: '2026-11-24T18:42:00+01:00',
      elements: [],
    },
    {
      area: 'PERSONAL',
      id: 'mail',
      source: 'MAIL',
      subject: 'Invoice 4711',
      from: 'Power company <billing@power.test>',
      status: 'ANALYZED',
      createdDate: '2026-11-24T08:00:00+01:00',
      elements: [{ id: 'e3', type: 'TASK' }],
    },
    {
      area: 'PERSONAL',
      id: 'mail-without-subject',
      source: 'MAIL',
      status: 'RECEIVED',
      createdDate: '2026-11-24T07:00:00+01:00',
      elements: [],
    },
  ],
};

async function renderPage(list?: InboundEventListDto) {
  const fakes = fakeRootStore(list);
  const result = await renderApp('/', { rootStore: fakes.rootStore });
  return { ...fakes, ...result, store: fakes.rootStore.inboundEventStore };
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
  it('that opening the page should result into the recent inputs with status and elements', async () => {
    // given
    const list = LIST;

    // when
    const { push } = await renderPage(list);

    // then
    const listSection = await screen.findByRole('region', { name: 'Letzte Eingaben' });
    const entries = within(listSection).getAllByRole('listitem');
    expect(entries).toHaveLength(5);
    expect(within(entry(entries, 0)).getByText('Analysiert')).toBeInTheDocument();
    expect(within(entry(entries, 0)).getByText('Termin')).toBeInTheDocument();
    expect(within(entry(entries, 0)).getByText('Aufgabe')).toBeInTheDocument();
    expect(within(entry(entries, 1)).getByText('Wird analysiert')).toBeInTheDocument();
    expect(within(entry(entries, 2)).getByText('Fehlgeschlagen')).toBeInTheDocument();
    expect(within(entry(entries, 3)).getByLabelText('E-Mail')).toBeInTheDocument();
    expect(within(entry(entries, 3)).getByText('Invoice 4711')).toHaveClass('has-text-weight-semibold');
    expect(within(entry(entries, 3)).getByText('Power company <billing@power.test>')).toBeInTheDocument();
    expect(within(entry(entries, 4)).getByText('(ohne Betreff)')).toBeInTheDocument();
    expect(within(entry(entries, 0)).getByRole('img', { name: 'Privat' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Mehr laden' })).toBeInTheDocument();
    expect(push.connect).toHaveBeenCalledTimes(1);
  });

  it('that no inputs should result into a hint for the first input', async () => {
    // given
    const list = undefined;

    // when
    await renderPage(list);

    // then
    expect(await screen.findByText('Noch keine Eingaben. Deine erste Eingabe erscheint hier.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Mehr laden' })).not.toBeInTheDocument();
  });

  it('that submitting an input should result into a sent input and a reset form', async () => {
    // given
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), '  Pay the invoice  ');
    await userEvent.click(screen.getByRole('button', { name: 'Rechnung' }));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
      body: { text: 'Pay the invoice', area: 'PERSONAL', typeHint: 'INVOICE' },
    });
    await waitFor(() => {
      expect(textField()).toHaveValue('');
    });
    expect(screen.getByRole('button', { name: 'Automatisch' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('that pressing ctrl and enter should result into a sent input without type hint', async () => {
    // given
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), 'Milk is empty');

    // when
    await userEvent.keyboard('{Control>}{Enter}{/Control}');

    // then
    await waitFor(() => {
      expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
        body: { text: 'Milk is empty', area: 'PERSONAL' },
      });
    });
  });

  it('that pressing enter alone should result into a new line instead of sending', async () => {
    // given
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), 'First line');

    // when
    await userEvent.keyboard('{Enter}');

    // then
    expect(textField()).toHaveValue('First line\n');
    expect(andyCore.POST).not.toHaveBeenCalled();
  });

  it('that submitting an empty text should result into a hint at the field without request', async () => {
    // given
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), '   ');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(screen.getByText('Bitte gib einen Text ein.')).toBeInTheDocument();
    expect(textField()).toHaveAttribute('aria-invalid', 'true');
    expect(andyCore.POST).not.toHaveBeenCalled();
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
    const { andyCore } = await renderPage();
    andyCore.POST.mockResolvedValueOnce({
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
    const { andyCore } = await renderPage();
    andyCore.POST.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await userEvent.type(textField(), 'Something');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Senden fehlgeschlagen.');
    expect(textField()).toHaveValue('Something');
  });

  it('that loading more should result into another request for older inputs', async () => {
    // given
    const { andyCore } = await renderPage(LIST);

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Mehr laden' }));

    // then
    expect(andyCore.GET).toHaveBeenCalledTimes(2);
  });

  it('that a failed list should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyCore.GET.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await renderApp('/', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(fakes.andyCore.GET).toHaveBeenCalledTimes(2);
    await waitFor(() => {
      expect(screen.queryByText('Die Liste konnte nicht geladen werden.')).not.toBeInTheDocument();
    });
  });

  it('that an interrupted live connection should result into a hint', async () => {
    // given
    const { push } = await renderPage();

    // when
    act(() => {
      push.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByRole('status')).toHaveTextContent('Live-Aktualisierung unterbrochen');
  });

  it('that leaving the page should result into a closed live connection', async () => {
    // given
    const { push, router } = await renderPage();

    // when
    await act(() => router.navigate('/tasks'));

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
  });

  it('that choosing a life area while all areas are shown should result into an input of this area', async () => {
    // given
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), 'Prepare the review');
    const areas = screen.getByRole('group', { name: 'Lebensbereich' });

    // when
    await userEvent.click(within(areas).getByRole('button', { name: 'Beruflich' }));
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
      body: { text: 'Prepare the review', area: 'WORK' },
    });
    expect(within(areas).getByRole('button', { name: 'Beruflich' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('that a shown life area should result into inputs of this area without a choice', async () => {
    // given
    writePreference(STORAGE_KEYS.lifeAreaFilter, 'WORK');
    const { andyCore } = await renderPage();
    await userEvent.type(textField(), 'Prepare the review');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(screen.queryByRole('group', { name: 'Lebensbereich' })).toBeNull();
    expect(
      screen.getByText('Wird unter „Beruflich“ gespeichert – umstellen über den Lebensbereich oben.'),
    ).toBeInTheDocument();
    expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
      body: { text: 'Prepare the review', area: 'WORK' },
    });
    expect(andyCore.GET).toHaveBeenCalledWith('/inbound-events', {
      params: { query: { page: 0, size: 10, area: ['WORK'] } },
    });
  });

  it('that a failed input should offer to analyze it again and the others not', async () => {
    // given
    const { andyCore } = await renderPage(LIST);
    const failed = (await screen.findByText('Plant the balcony')).closest('li') as HTMLElement;
    const pending = screen.getByText('Milk is empty').closest('li') as HTMLElement;

    // then
    expect(within(pending).queryByRole('button', { name: 'Erneut analysieren' })).not.toBeInTheDocument();

    // when
    await userEvent.click(within(failed).getByRole('button', { name: 'Erneut analysieren' }));

    // then
    await waitFor(() => {
      expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/{id}/retry', { params: { path: { id: 'failed' } } });
    });
  });

  it('that a refused retry should result into a message', async () => {
    // given
    const { andyCore } = await renderPage(LIST);
    andyCore.POST.mockResolvedValueOnce({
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

  describe('email drop zone', () => {
    afterEach(() => {
      vi.unstubAllEnvs();
    });

    it('that the drop zone should be offered in the local edition only', async () => {
      // when
      await renderPage();

      // then
      expect(screen.queryByRole('region', { name: 'E-Mails ablegen' })).not.toBeInTheDocument();

      // when
      vi.stubEnv('VITE_AUTH_MODE', 'local');
      const second = await renderPage();

      // then
      expect(within(second.container).getByRole('region', { name: 'E-Mails ablegen' })).toBeInTheDocument();
    });

    it('that dropping email files should hand them over and show the result and the unreadable ones', async () => {
      // given
      vi.stubEnv('VITE_AUTH_MODE', 'local');
      const { andyMail } = await renderPage();
      andyMail.POST.mockResolvedValueOnce({
        data: { imported: 2, alreadyKnown: 1, failed: ['broken.msg'] },
        error: undefined,
        response: new Response(),
      });
      const zone = screen.getByText('E-Mails ablegen').closest('.email-drop') as HTMLElement;
      const dropped = new File(['x'], 'invoice.eml');

      // when
      fireEvent.dragOver(zone);
      expect(zone).toHaveClass('is-over');
      fireEvent.dragLeave(zone);
      expect(zone).not.toHaveClass('is-over');
      fireEvent.drop(zone, { dataTransfer: { files: [dropped] } });

      // then
      expect(await screen.findByText('2 übernommen, 1 schon bekannt.')).toBeInTheDocument();
      expect(screen.getByText('Nicht lesbar: broken.msg')).toBeInTheDocument();
      expect(andyMail.POST).toHaveBeenCalledWith(
        '/emails/files',
        expect.objectContaining({
          params: { query: { area: 'PERSONAL' } },
        }),
      );

      // when
      await userEvent.click(screen.getByRole('button', { name: 'Meldung schließen' }));

      // then
      expect(screen.queryByText('2 übernommen, 1 schon bekannt.')).not.toBeInTheDocument();
    });

    it('that choosing files should hand them over and other formats should result into a hint', async () => {
      // given
      vi.stubEnv('VITE_AUTH_MODE', 'local');
      const { andyMail } = await renderPage();
      const input = document.querySelector('#email-drop-input') as HTMLInputElement;

      // when
      await userEvent.upload(input, new File(['x'], 'invoice.msg'), { applyAccept: false });

      // then
      await waitFor(() => {
        expect(andyMail.POST).toHaveBeenCalledTimes(1);
      });

      // when
      await userEvent.upload(input, new File(['x'], 'notes.txt'), { applyAccept: false });

      // then
      expect(await screen.findByText('Nur .eml- und .msg-Dateien werden übernommen.')).toBeInTheDocument();
      expect(andyMail.POST).toHaveBeenCalledTimes(1);
    });
  });
});
