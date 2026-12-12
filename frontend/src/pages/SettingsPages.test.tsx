import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { AI_SETTING, OAUTH_APPLICATION, fakeRootStore, renderApp } from '../test';

function failure(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

describe('AiSettingPage', () => {
  it('that opening the AI setting should result into the AI setting with tabs and a stored key hint', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Modell')).toHaveValue('llama3');
    expect(screen.getByLabelText('Anbieter')).toHaveValue('OLLAMA');
    expect(screen.getByLabelText('Basis-URL')).toHaveValue('https://ollama.example.org');
    expect(screen.getByLabelText('API-Key')).toHaveValue('');
    expect(screen.getByText(/Ein Key ist gespeichert/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'KI' })).toHaveClass('active');
    expect(screen.getByRole('link', { name: 'Element-Typen' })).toBeInTheDocument();
  });

  it('that ollama without the permission of the operator should result into a hint that other providers do not show', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // then
    expect(screen.getByRole('note')).toHaveTextContent('vom Betreiber freigeschaltet');

    // when
    await userEvent.selectOptions(screen.getByLabelText('Anbieter'), 'ANTHROPIC');

    // then
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('that ollama with the permission of the operator should result into no hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { ai: { ...AI_SETTING, ollamaAllowed: true } });

    // when
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // then
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('that saving should result into an update without an empty key and url and testing into the answer', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // when
    await userEvent.clear(screen.getByLabelText('Basis-URL'));
    await userEvent.selectOptions(screen.getByLabelText('Anbieter'), 'ANTHROPIC');
    await userEvent.clear(screen.getByLabelText('Modell'));
    await userEvent.type(screen.getByLabelText('Modell'), ' claude ');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenCalledWith('/settings/ai', {
      body: { type: 'ANTHROPIC', model: 'claude', askMaxToolCalls: 6, askMaxResults: 20 },
    });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verbindung testen' }));

    // then
    expect(await screen.findByRole('status')).toHaveTextContent('Die KI antwortet: Hello');
  });

  it('that a new key and url should be sent and a failing test shown', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');
    fakes.andySettings.POST.mockResolvedValueOnce({
      data: { ok: false, message: 'denied' },
      error: undefined,
      response: new Response(),
    });

    // when
    await userEvent.type(screen.getByLabelText('API-Key'), 'secret');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await userEvent.click(screen.getByRole('button', { name: 'Verbindung testen' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenCalledWith('/settings/ai', {
      body: {
        type: 'OLLAMA',
        baseUrl: 'https://ollama.example.org',
        model: 'llama3',
        apiKey: 'secret',
        askMaxToolCalls: 6,
        askMaxResults: 20,
      },
    });
    expect(await screen.findByRole('status')).toHaveTextContent('Die KI antwortet nicht: denied');
  });

  it('that saving without a model should result into a hint and no update', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // when
    await userEvent.clear(screen.getByLabelText('Modell'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib ein Modell ein.')).toBeInTheDocument();
    expect(fakes.andySettings.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Modell'), 'x');

    // then
    expect(screen.queryByText('Bitte gib ein Modell ein.')).toBeNull();
  });

  it('that the limits of the questions should be shown, changed and kept when left empty', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    expect(await screen.findByLabelText('Nachschläge je Frage (1–20)')).toHaveValue(6);
    expect(screen.getByLabelText('Treffer je Nachschlag (1–100)')).toHaveValue(20);

    // when
    await userEvent.clear(screen.getByLabelText('Nachschläge je Frage (1–20)'));
    await userEvent.clear(screen.getByLabelText('Treffer je Nachschlag (1–100)'));
    await userEvent.type(screen.getByLabelText('Treffer je Nachschlag (1–100)'), '50');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenCalledWith('/settings/ai', {
      body: { type: 'OLLAMA', baseUrl: 'https://ollama.example.org', model: 'llama3', askMaxResults: 50 },
    });

    // when
    await userEvent.clear(screen.getByLabelText('Treffer je Nachschlag (1–100)'));
    await userEvent.type(screen.getByLabelText('Nachschläge je Frage (1–20)'), '3');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenLastCalledWith('/settings/ai', {
      body: { type: 'OLLAMA', baseUrl: 'https://ollama.example.org', model: 'llama3', askMaxToolCalls: 3 },
    });
  });

  it('that limits outside the range should result into a hint and no update', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // when
    await userEvent.clear(screen.getByLabelText('Nachschläge je Frage (1–20)'));
    await userEvent.type(screen.getByLabelText('Nachschläge je Frage (1–20)'), '21');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText(/Bitte gib ganze Zahlen ein/)).toBeInTheDocument();
    expect(fakes.andySettings.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Treffer je Nachschlag (1–100)'), '1');

    // then
    expect(screen.queryByText(/Bitte gib ganze Zahlen ein/)).toBeNull();
  });

  it('that a refused setting should result into a notice', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.PUT.mockResolvedValueOnce(failure(400));
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Modell');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Andy konnte die Einstellung nicht annehmen');
  });

  it('that no setting should result into an empty form, no key hint and no test', async () => {
    // given
    const fakes = fakeRootStore(undefined, { ai: null });

    // when
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Modell')).toHaveValue('');
    expect(screen.getByLabelText('Anbieter')).toHaveValue('ANTHROPIC');
    expect(screen.getByText('Noch kein Key gespeichert.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Verbindung testen' })).toBeDisabled();
  });

  it('that a member should result into the owner notice and a failing load into a retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(403));

    // when
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText(/nur für Owner/)).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/ai', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByLabelText('Modell')).toHaveValue(AI_SETTING.model);
  });
});

describe('ElementTypesPage', () => {
  it('that opening the types should result into a checkbox each and changing one into a request', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/element-types', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('checkbox', { name: 'Aufgaben' })).toBeChecked();
    expect(screen.getByRole('checkbox', { name: 'Notizen' })).not.toBeChecked();
    expect(screen.queryByText('Ohne aktiven Typ analysiert Andy nichts.')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Notizen' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenCalledWith('/settings/element-types/{type}', {
      params: { path: { type: 'NOTE' } },
      body: { active: true },
    });
    expect(await screen.findByRole('checkbox', { name: 'Notizen' })).toBeChecked();
  });

  it('that no active type should result into a hint and a refused change into an error', async () => {
    // given
    const fakes = fakeRootStore(undefined, { elementTypes: [{ type: 'TASK', active: false }] });
    fakes.andySettings.PUT.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/element-types', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Aufgaben' }));

    // then
    expect(screen.getByText('Ohne aktiven Typ analysiert Andy nichts.')).toBeInTheDocument();
    expect(await screen.findByRole('alert')).toHaveTextContent('Die Änderung konnte nicht gespeichert werden.');
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/element-types', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('checkbox', { name: 'Aufgaben' })).toBeInTheDocument();
  });

  it('that a member should result into the owner notice', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(403));

    // when
    await renderApp('/settings/element-types', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText(/nur für Owner/)).toBeInTheDocument();
  });
});

describe('OAuthApplicationPage', () => {
  it('that opening the page should result into the client id and a hint for the stored secret', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Client-ID')).toHaveValue(OAUTH_APPLICATION.clientId);
    expect(screen.getByLabelText('Client-Secret')).toHaveValue('');
    expect(screen.getByText(/Ein Secret ist gespeichert/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'OAuth-App' })).toHaveClass('active');
  });

  it('that saving should send the id without an empty secret and a missing id should be refused', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Client-ID');

    // when
    await userEvent.clear(screen.getByLabelText('Client-ID'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib die Client-ID ein.')).toBeInTheDocument();
    expect(fakes.andySettings.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Client-ID'), ' new-id ');
    await userEvent.type(screen.getByLabelText('Client-Secret'), 'new-secret');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySettings.PUT).toHaveBeenCalledWith('/settings/oauth/{provider}', {
      params: { path: { provider: 'GOOGLE' } },
      body: { clientId: 'new-id', clientSecret: 'new-secret' },
    });
  });

  it('that removing the application and a failing save should be shown', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Client-ID');

    // when
    fakes.andySettings.PUT.mockResolvedValueOnce(failure(400));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('nicht annehmen');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Entfernen' }));

    // then
    expect(fakes.andySettings.DELETE).toHaveBeenCalled();
    expect(await screen.findByText(/Kein Secret gespeichert/)).toBeInTheDocument();
  });

  it('that an application without secret, a forbidden member and a failing load should be shown', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce({
      data: { items: [{ ...OAUTH_APPLICATION, clientSecretSet: false }] },
      error: undefined,
      response: new Response(null, { status: 200 }),
    });

    // when
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText(/Kein Secret gespeichert/)).toBeInTheDocument();
  });

  it('that a member should see the owner notice', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(403));

    // when
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText(/nur für Owner/)).toBeInTheDocument();
  });

  it('that a failing load should offer to try again', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySettings.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/oauth', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByLabelText('Client-ID')).toHaveValue(OAUTH_APPLICATION.clientId);
  });
});
