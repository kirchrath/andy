import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import type { AskEvent } from '../api';
import { fakeRootStore, renderApp } from '../test';

const SOURCE_ID = '0b0e2d6a-6c0b-4d4e-9d36-5f2f0f6c7a11';
const OTHER_ID = '1c1f3e7b-7d1c-4e5f-8e47-6a3a1a7d8b22';

const ANSWER: AskEvent[] = [
  { type: 'step', tool: 'searchElements', arguments: { text: 'tax', kinds: '[TASK]' }, found: 2 },
  { type: 'step', tool: 'unknownTool', arguments: {} },
  {
    type: 'text',
    text: `You have one task [src:${SOURCE_ID}] and a note [src:${OTHER_ID}] and [src:${'f'.repeat(8)}-0000-0000-0000-${'a'.repeat(12)}].`,
  },
  {
    type: 'sources',
    sources: [
      { id: SOURCE_ID, kind: 'TASK', title: 'Pay the bill' },
      { id: OTHER_ID, kind: 'NOTE', title: 'Tax idea' },
    ],
  },
  { type: 'done', toolCallsLimited: true },
];

async function renderPage(
  options: Parameters<typeof fakeRootStore>[1] = { askEvents: ANSWER },
  area = 'WORK',
  prepare: (fakes: ReturnType<typeof fakeRootStore>) => void = () => undefined,
) {
  const fakes = fakeRootStore(undefined, options);
  fakes.rootStore.lifeAreaStore.changeFilter(area as 'WORK');
  prepare(fakes);
  const rendered = await renderApp('/ask', { rootStore: fakes.rootStore });
  await screen.findByRole('heading', { level: 1, name: 'Fragen an Andy' });
  return { ...fakes, ...rendered };
}

async function ask(text: string) {
  await userEvent.type(screen.getByLabelText('Frage'), text);
  await userEvent.click(screen.getByRole('button', { name: 'Fragen' }));
}

describe('AskPage', () => {
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllEnvs();
    vi.restoreAllMocks();
  });

  it('that opening the page should check the status and show the navigation entry', async () => {
    // when
    const { andyAsk } = await renderPage();

    // then
    await waitFor(() => {
      expect(andyAsk.GET).toHaveBeenCalledWith('/ask/status', { params: { query: { area: 'WORK' } } });
    });
    expect(screen.getByRole('link', { name: 'Fragen' })).toHaveAttribute('href', '/ask');
    expect(screen.getByRole('button', { name: 'Neues Gespräch' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Fragen' })).toBeDisabled();
  });

  it('that a question should show the answer with numbered source links, the sources and how it was searched', async () => {
    // given
    const { ask: asked } = await renderPage();

    // when
    await ask('What is due?');

    // then
    await screen.findByText(/You have one task/);
    expect(asked.requests[0]).toEqual({ area: 'WORK', messages: [{ role: 'USER', content: 'What is due?' }] });
    const marks = screen.getAllByRole('link', { name: /^\[\d]$/ });
    expect(marks.map((mark) => mark.getAttribute('href'))).toEqual([`/tasks/${SOURCE_ID}`, `/notes/${OTHER_ID}`]);
    const sources = screen.getByRole('list', { name: 'Quellen' });
    expect(within(sources).getByRole('link', { name: 'Pay the bill' })).toHaveAttribute('href', `/tasks/${SOURCE_ID}`);
    expect(
      screen.getByText('Andy musste mit dem antworten, was er bis dahin gefunden hatte; die Suche war begrenzt.'),
    ).toBeInTheDocument();
    await userEvent.click(screen.getByText('Wie gesucht wurde (2)'));
    expect(screen.getByText('Suche')).toBeInTheDocument();
    expect(screen.getByText('(text: tax, kinds: [TASK])', { exact: false })).toBeInTheDocument();
    expect(screen.getByText('→ 2 Treffer', { exact: false })).toBeInTheDocument();
    expect(screen.getByText('unknownTool')).toBeInTheDocument();
    expect(screen.getByLabelText('Frage')).toHaveValue('');
  });

  it('that Enter should send the question and Shift + Enter should not', async () => {
    // given
    const { ask: asked } = await renderPage();
    await userEvent.type(screen.getByLabelText('Frage'), 'First{Shift>}{Enter}{/Shift}line');

    // when
    await userEvent.type(screen.getByLabelText('Frage'), '{Enter}');

    // then
    await waitFor(() => {
      expect(asked.requests).toHaveLength(1);
    });
    expect(asked.requests[0]?.messages[0]?.content).toBe('First\nline');
  });

  it('that copying the answer should put it into the clipboard without the markers', async () => {
    // given
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    const writeText = vi.spyOn(navigator.clipboard, 'writeText');
    await renderPage();
    await ask('What is due?');
    await screen.findByText(/You have one task/);

    // when
    await user.click(screen.getByRole('button', { name: 'Antwort kopieren' }));

    // then
    expect(writeText).toHaveBeenCalledWith('You have one task and a note and.');
    expect(await screen.findByRole('button', { name: 'Kopiert' })).toBeInTheDocument();
    await act(async () => {
      await vi.advanceTimersByTimeAsync(2100);
    });
    expect(screen.getByRole('button', { name: 'Antwort kopieren' })).toBeInTheDocument();
  });

  it('that a question without provider should show the hint and no input', async () => {
    // when
    await renderPage({ askStatus: { configured: false } });

    // then
    expect(await screen.findByText(/keine KI eingerichtet/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Fragen' })).toBeDisabled();
  });

  it('that in the local edition the hint should lead to the settings', async () => {
    // given
    vi.stubEnv('VITE_AUTH_MODE', 'local');

    // when
    await renderPage({ askStatus: { configured: false } });

    // then
    expect(await screen.findByRole('link', { name: 'Zu den Einstellungen' })).toHaveAttribute('href', '/settings');
  });

  it('that proposals with missing fields should show empty fields', async () => {
    // given
    await renderPage({
      askEvents: [
        { type: 'proposal', proposal: { type: 'CREATE' } },
        { type: 'proposal', proposal: { type: 'CHANGE_TAGS', elementId: 't1', elementKind: 'TASK', addTags: ['a'] } },
        {
          type: 'proposal',
          proposal: { type: 'CHANGE_TAGS', elementId: 't1', elementKind: 'TASK', removeTags: ['b'] },
        },
        { type: 'done', toolCallsLimited: false },
      ],
    });

    // when
    await ask('Hi');

    // then
    expect(await screen.findByLabelText('Eingabe')).toHaveValue('');
    expect(
      screen.getAllByLabelText('Tags hinzufügen (mit Komma trennen)').map((input) => (input as HTMLInputElement).value),
    ).toEqual(['a', '']);
    expect(
      screen.getAllByLabelText('Tags entfernen (mit Komma trennen)').map((input) => (input as HTMLInputElement).value),
    ).toEqual(['', 'b']);
  });

  it('that a failing status check should offer a retry', async () => {
    // given
    const { andyAsk } = await renderPage(undefined, 'WORK', (fakes) => {
      fakes.andyAsk.GET.mockRejectedValueOnce(new Error('down'));
    });
    expect(await screen.findByText('Andy konnte nicht prüfen, ob die KI bereitsteht.')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    await waitFor(() => {
      expect(screen.queryByText('Andy konnte nicht prüfen, ob die KI bereitsteht.')).not.toBeInTheDocument();
    });
    expect(andyAsk.GET).toHaveBeenCalledTimes(2);
  });

  it('that errors of the answer should be shown by their code', async () => {
    // given
    await renderPage({ askEvents: [{ type: 'error', code: 'NO_TOOL_SUPPORT', message: 'x' }] });

    // when
    await ask('Hi');

    // then
    expect(await screen.findByText(/unterstützt keine Werkzeuge/)).toBeInTheDocument();
  });

  it('that an unknown error code should be shown as a general failure', async () => {
    // given
    await renderPage({ askEvents: [{ type: 'error', code: 'WEIRD', message: 'x' }] });

    // when
    await ask('Hi');

    // then
    expect(await screen.findByText(/konnte nicht beantwortet werden/)).toBeInTheDocument();
  });

  it('that all shown areas should ask for the area first', async () => {
    // given
    const { andyAsk, ask: asked } = await renderPage({ askEvents: ANSWER }, 'ALL');
    expect(screen.getByLabelText('Frage')).toBeDisabled();

    // when
    await userEvent.click(
      within(screen.getByRole('group', { name: 'Lebensbereich der Frage' })).getByRole('button', { name: 'Beruflich' }),
    );
    await ask('What is due?');

    // then
    await screen.findByText(/You have one task/);
    expect(andyAsk.GET).toHaveBeenCalledWith('/ask/status', { params: { query: { area: 'WORK' } } });
    expect(asked.requests[0]?.area).toBe('WORK');
  });

  it('that a new conversation should clear the messages', async () => {
    // given
    await renderPage();
    await ask('What is due?');
    await screen.findByText(/You have one task/);

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neues Gespräch' }));

    // then
    expect(screen.queryByText(/You have one task/)).not.toBeInTheDocument();
  });

  it('that an answer in progress should show that Andy is looking and be stoppable', async () => {
    // given
    let release: () => void = () => undefined;
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    await renderPage(undefined, 'WORK', (fakes) => {
      fakes.ask.streamer.mockImplementation(async function* (_request, signal) {
        await gate;
        signal.throwIfAborted();
        yield { type: 'done', toolCallsLimited: false };
      });
    });

    // when
    await ask('What is due?');
    expect(await screen.findByText('Andy sucht …')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Stoppen' }));
    release();

    // then
    expect(await screen.findByText('Angehalten.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Stoppen' })).not.toBeInTheDocument();
  });

  it('that a proposal to create should be editable and be applied like the quick input', async () => {
    // given
    const { andyCore } = await renderPage({
      askEvents: [
        { type: 'text', text: 'Proposed.' },
        { type: 'proposal', proposal: { type: 'CREATE', text: 'Call the tax adviser' } },
        { type: 'done', toolCallsLimited: false },
      ],
    });
    await ask('Remind me');
    const card = await screen.findByRole('group', { name: 'Andy schlägt vor, etwas anzulegen:' });

    // when
    const text = within(card).getByLabelText('Eingabe');
    await userEvent.clear(text);
    await userEvent.type(text, 'Call the tax adviser on Friday');
    await userEvent.click(within(card).getByRole('button', { name: 'Übernehmen' }));

    // then
    expect(await within(card).findByRole('link', { name: 'Ansehen' })).toHaveAttribute('href', '/');
    expect(andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
      body: { text: 'Call the tax adviser on Friday', area: 'WORK' },
    });
    expect(within(card).queryByRole('button', { name: 'Übernehmen' })).not.toBeInTheDocument();
  });

  it('that a proposal to complete a task should be applied or discarded', async () => {
    // given
    const { andyTask } = await renderPage({
      askEvents: [
        {
          type: 'proposal',
          proposal: { type: 'COMPLETE_TASK', elementId: 't1', elementKind: 'TASK', elementTitle: 'Pay the bill' },
        },
        {
          type: 'proposal',
          proposal: { type: 'REOPEN_TASK', elementId: 't2', elementKind: 'TASK', elementTitle: 'Old chore' },
        },
        { type: 'text', text: 'Done.' },
        { type: 'done', toolCallsLimited: false },
      ],
    });
    await ask('Complete it');
    const complete = await screen.findByRole('group', { name: 'Andy schlägt vor, diese Aufgabe zu erledigen:' });
    const reopen = screen.getByRole('group', { name: 'Andy schlägt vor, diese Aufgabe wieder zu öffnen:' });

    // when
    await userEvent.click(within(complete).getByRole('button', { name: 'Übernehmen' }));
    await userEvent.click(within(reopen).getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(await within(complete).findByRole('link', { name: 'Ansehen' })).toHaveAttribute('href', '/tasks/t1');
    expect(andyTask.POST).toHaveBeenCalledWith('/tasks/{id}/complete', { params: { path: { id: 't1' } } });
    expect(within(reopen).getByText('Verworfen.')).toBeInTheDocument();
  });

  it('that a proposal for tags should take over edited tags and show a failure', async () => {
    // given
    const { andyTask } = await renderPage(
      {
        askEvents: [
          {
            type: 'proposal',
            proposal: {
              type: 'CHANGE_TAGS',
              elementId: 't1',
              elementKind: 'TASK',
              elementTitle: 'Pay the bill',
              addTags: ['tax'],
              removeTags: ['old'],
            },
          },
          { type: 'text', text: 'Done.' },
          { type: 'done', toolCallsLimited: false },
        ],
      },
      'WORK',
      (fakes) => {
        fakes.andyTask.PUT.mockResolvedValue({
          data: undefined,
          error: undefined,
          response: new Response(null, { status: 409 }),
        });
      },
    );
    await ask('Tag it');
    const card = await screen.findByRole('group', { name: 'Andy schlägt vor, Tags zu ändern bei:' });

    // when
    const add = within(card).getByLabelText('Tags hinzufügen (mit Komma trennen)');
    expect(add).toHaveValue('tax');
    await userEvent.clear(add);
    await userEvent.type(add, 'tax, home,, ');
    await userEvent.click(within(card).getByLabelText('Tags entfernen (mit Komma trennen)'));
    await userEvent.click(within(card).getByRole('button', { name: 'Übernehmen' }));

    // then
    expect(await within(card).findByText(/inzwischen geändert/)).toBeInTheDocument();
    expect(andyTask.PUT).toHaveBeenCalledWith(
      '/tasks/{id}',
      expect.objectContaining({
        body: expect.objectContaining({ tags: expect.arrayContaining(['tax', 'home']) as unknown }) as unknown,
      }),
    );
  });

  it('that a proposal for the project should offer the projects and show a failed request', async () => {
    // given
    await renderPage(
      {
        askEvents: [
          {
            type: 'proposal',
            proposal: { type: 'SET_PROJECT', elementId: 'a1', elementKind: 'ALERT', elementTitle: 'Disk' },
          },
          { type: 'done', toolCallsLimited: false },
        ],
      },
      'WORK',
      (fakes) => {
        fakes.andyAlert.PUT.mockRejectedValue(new Error('down'));
      },
    );
    await ask('Move it');
    const card = await screen.findByRole('group', { name: 'Andy schlägt vor, das Projekt zu ändern bei:' });

    // when
    await userEvent.selectOptions(within(card).getByLabelText('Projekt'), '');
    await userEvent.click(within(card).getByRole('button', { name: 'Übernehmen' }));

    // then
    expect(await within(card).findByText('Der Vorschlag konnte nicht übernommen werden.')).toBeInTheDocument();
    expect(within(card).getByText('Kein Projekt')).toBeInTheDocument();
  });
});
