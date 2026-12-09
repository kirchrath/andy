import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { ASK_CONVERSATION, fakeRootStore, renderApp } from '../test';

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('AskPage', () => {
  it('that opening the page and a conversation should result into its questions, answers and linked sources', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/ask', { rootStore: fakes.rootStore });
    expect(screen.getByRole('link', { name: 'Fragen' })).toHaveClass('active');

    // when
    await userEvent.click(await screen.findByRole('button', { name: ASK_CONVERSATION.title }));

    // then
    expect(await screen.findByText('The electricity bill is open.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: ASK_CONVERSATION.title })).toHaveAttribute('aria-current', 'true');
    expect(screen.getByRole('link', { name: 'Aufgabe: Pay the electricity bill' })).toHaveAttribute(
      'href',
      '/tasks/task-1',
    );
  });

  it('that asking should result into the answer in the conversation and a disabled send button without text', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/ask', { rootStore: fakes.rootStore });
    await screen.findByRole('button', { name: ASK_CONVERSATION.title });
    expect(screen.getByText(/Stell eine Frage/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Fragen' })).toBeDisabled();

    // when
    await userEvent.type(screen.getByRole('textbox', { name: 'Deine Frage' }), 'What is open?');
    await userEvent.click(screen.getByRole('button', { name: 'Fragen' }));

    // then
    expect(fakes.andyAsk.POST).toHaveBeenCalledWith('/conversations/{id}/messages', {
      params: { path: { id: 'conversation-new' } },
      body: { text: 'What is open?' },
      parseAs: 'stream',
    });
    expect(await screen.findByText('The electricity bill is open.')).toBeInTheDocument();
    expect(screen.getByRole('textbox', { name: 'Deine Frage' })).toHaveValue('');
  });

  it('that the question and a hint should show while the answer has not arrived', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyAsk.POST.mockImplementation((path: string) =>
      path === '/conversations'
        ? Promise.resolve({ data: { ...ASK_CONVERSATION, id: 'new' }, response: new Response(null, { status: 201 }) })
        : new Promise(() => undefined),
    );
    await renderApp('/ask', { rootStore: fakes.rootStore });
    await screen.findByRole('button', { name: ASK_CONVERSATION.title });

    // when
    await userEvent.type(screen.getByRole('textbox', { name: 'Deine Frage' }), 'Soon?');
    await userEvent.click(screen.getByRole('button', { name: 'Fragen' }));

    // then
    expect(await screen.findByText('Andy sucht …')).toBeInTheDocument();
    expect(screen.getByText('Soon?')).toBeInTheDocument();
  });

  it('that a missing AI setting should result into a hint with a link to the settings', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyAsk.POST.mockResolvedValueOnce({
      data: { ...ASK_CONVERSATION, id: 'new' },
      response: new Response(null, { status: 201 }),
    });
    fakes.andyAsk.POST.mockResolvedValueOnce(status(409));
    await renderApp('/ask', { rootStore: fakes.rootStore });
    await screen.findByRole('button', { name: ASK_CONVERSATION.title });

    // when
    await userEvent.type(screen.getByRole('textbox', { name: 'Deine Frage' }), 'Hello');
    await userEvent.click(screen.getByRole('button', { name: 'Fragen' }));

    // then
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Andy hat noch keine KI');
    expect(within(alert).getByRole('link', { name: 'Zu den Einstellungen' })).toHaveAttribute('href', '/settings/ai');
  });

  it('that a failing question should result into a notice without a link', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyAsk.POST.mockRejectedValueOnce(new Error('offline'));
    await renderApp('/ask', { rootStore: fakes.rootStore });
    await screen.findByRole('button', { name: ASK_CONVERSATION.title });

    // when
    await userEvent.type(screen.getByRole('textbox', { name: 'Deine Frage' }), 'Hello');
    await userEvent.click(screen.getByRole('button', { name: 'Fragen' }));

    // then
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Das hat nicht geklappt');
    expect(within(alert).queryByRole('link')).toBeNull();
  });

  it('that deleting and starting anew should result into a reloaded list and an empty conversation', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/ask', { rootStore: fakes.rootStore });
    await userEvent.click(await screen.findByRole('button', { name: ASK_CONVERSATION.title }));
    await screen.findByText('The electricity bill is open.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neues Gespräch' }));

    // then
    expect(screen.queryByText('The electricity bill is open.')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: `Gespräch löschen: ${ASK_CONVERSATION.title}` }));

    // then
    expect(fakes.andyAsk.DELETE).toHaveBeenCalledWith('/conversations/{id}', {
      params: { path: { id: 'conversation-1' } },
    });
  });

  it('that a conversation without a title and an empty or failing list should be shown', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyAsk.GET.mockResolvedValueOnce({
      data: [{ ...ASK_CONVERSATION, title: '' }],
      error: undefined,
      response: new Response(),
    });
    await renderApp('/ask', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('button', { name: 'Neues Gespräch', description: '' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Gespräch löschen: Neues Gespräch' })).toBeInTheDocument();
  });

  it('that no conversations and a failing list should result into a hint and a retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyAsk.GET.mockResolvedValueOnce({ data: [], error: undefined, response: new Response() });
    const { unmount } = await renderApp('/ask', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Noch keine Gespräche.')).toBeInTheDocument();
    unmount();

    // given
    const failing = fakeRootStore();
    failing.andyAsk.GET.mockResolvedValueOnce(status(500));
    await renderApp('/ask', { rootStore: failing.rootStore });

    // then
    expect(await screen.findByText('Die Gespräche konnten nicht geladen werden.')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('button', { name: ASK_CONVERSATION.title })).toBeInTheDocument();
  });
});
