import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { AiSettingListDto, MailSettingListDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

const AI: AiSettingListDto = {
  items: [
    { area: 'PERSONAL', apiKeySet: false },
    { area: 'WORK', apiKeySet: true, data: { type: 'ANTHROPIC', baseUrl: 'http://claude.test', model: 'claude' } },
  ],
};
const MAIL: MailSettingListDto = {
  accounts: [
    {
      name: 'work',
      passwordSet: false,
      data: { username: 'me@x', host: 'imap.x', port: 993, folder: 'INBOX', area: 'WORK' },
    },
    {
      name: 'home',
      passwordSet: true,
      data: { username: 'me@h', host: 'imap.h', port: 993, folder: 'INBOX', area: 'PERSONAL' },
    },
  ],
  directories: [{ name: 'outlook', data: { path: '/in', area: 'PERSONAL' } }],
};

async function renderPage(aiSettings: AiSettingListDto = AI, mailSettings: MailSettingListDto = MAIL) {
  const fakes = fakeRootStore(undefined, { aiSettings, mailSettings });
  const rendered = await renderApp('/settings', { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

describe('SettingsPage', () => {
  it('that opening the page should result into the AI of each area, the accounts and the directories', async () => {
    // when
    await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Einstellungen' })).toBeInTheDocument();
    const work = await screen.findByRole('form', { name: 'KI für Beruflich' });
    expect(within(work).getByLabelText('Modell')).toHaveValue('claude');
    expect(within(work).getByLabelText('Adresse')).toHaveValue('http://claude.test');
    expect(within(work).getByLabelText('API-Schlüssel')).toHaveAttribute(
      'placeholder',
      'gespeichert, leer lassen zum Behalten',
    );
    const personal = screen.getByRole('form', { name: 'KI für Privat' });
    expect(within(personal).getByText('Noch keine KI eingestellt.')).toBeInTheDocument();
    expect(within(personal).queryByLabelText('API-Schlüssel')).not.toBeInTheDocument();
    expect(within(personal).getByRole('button', { name: 'Verbindung testen' })).toBeDisabled();
    expect(screen.getByRole('status')).toHaveTextContent('Ohne KI-Einstellung');
    expect(screen.getByText('me@x · imap.x:993 · INBOX')).toBeInTheDocument();
    expect(screen.getAllByText('Kein Passwort hinterlegt')).toHaveLength(1);
    expect(screen.getByText('/in')).toBeInTheDocument();
  });

  it('that saving the AI of an area should result into the setting and the key', async () => {
    // given
    const { andyCore } = await renderPage();
    const personal = await screen.findByRole('form', { name: 'KI für Privat' });

    // when
    await userEvent.selectOptions(within(personal).getByLabelText('Anbieter'), 'OPENAI');
    await userEvent.type(within(personal).getByLabelText('Modell'), ' gpt ');
    await userEvent.type(within(personal).getByLabelText('API-Schlüssel'), 'sk-1');
    await userEvent.click(within(personal).getByRole('button', { name: 'Speichern' }));

    // then
    await waitFor(() => {
      expect(andyCore.PUT).toHaveBeenCalledWith('/settings/ai/{area}', {
        params: { path: { area: 'PERSONAL' } },
        body: { type: 'OPENAI', model: 'gpt' },
      });
    });
    await waitFor(() => {
      expect(andyCore.PUT).toHaveBeenCalledWith('/settings/secrets/{name}', {
        params: { path: { name: 'ai.PERSONAL' } },
        body: { value: 'sk-1' },
      });
    });
  });

  it('that saving without a model should result into a hint and no request', async () => {
    // given
    const { andyCore } = await renderPage();
    const personal = await screen.findByRole('form', { name: 'KI für Privat' });

    // when
    await userEvent.click(within(personal).getByRole('button', { name: 'Speichern' }));

    // then
    expect(within(personal).getByText('Bitte ein Modell angeben.')).toBeInTheDocument();
    expect(andyCore.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(within(personal).getByLabelText('Modell'), 'llama');

    // then
    expect(within(personal).queryByText('Bitte ein Modell angeben.')).not.toBeInTheDocument();
  });

  it('that a base address should be sent and testing should result into the answer', async () => {
    // given
    const { andyCore } = await renderPage();
    const work = await screen.findByRole('form', { name: 'KI für Beruflich' });

    // when
    await userEvent.clear(within(work).getByLabelText('Adresse'));
    await userEvent.type(within(work).getByLabelText('Adresse'), 'http://claude.test');
    await userEvent.click(within(work).getByRole('button', { name: 'Speichern' }));
    await userEvent.click(within(work).getByRole('button', { name: 'Verbindung testen' }));

    // then
    await waitFor(() => {
      expect(andyCore.PUT).toHaveBeenCalledWith('/settings/ai/{area}', {
        params: { path: { area: 'WORK' } },
        body: { type: 'ANTHROPIC', baseUrl: 'http://claude.test', model: 'claude' },
      });
    });
    expect(await within(work).findByText('Die Verbindung funktioniert.')).toBeInTheDocument();
  });

  it('that a failing test should result into the reason', async () => {
    // given
    const { andyCore } = await renderPage();
    andyCore.POST.mockResolvedValueOnce({
      data: { ok: false, message: 'connection refused' },
      error: undefined,
      response: new Response(),
    });
    const work = await screen.findByRole('form', { name: 'KI für Beruflich' });

    // when
    await userEvent.click(within(work).getByRole('button', { name: 'Verbindung testen' }));

    // then
    expect(await within(work).findByText('Die Verbindung schlägt fehl: connection refused')).toBeInTheDocument();
  });

  it('that setting up an account should result into the account and its password', async () => {
    // given
    const { andyMail } = await renderPage();
    const form = await screen.findByRole('form', { name: 'Postfach einrichten' });

    // when
    await userEvent.type(within(form).getByLabelText('Name'), 'private');
    await userEvent.type(within(form).getByLabelText('Benutzer (Adresse)'), ' me@y ');
    await userEvent.type(within(form).getByLabelText('IMAP-Server'), 'imap.y');
    await userEvent.clear(within(form).getByLabelText('Ordner'));
    await userEvent.type(within(form).getByLabelText('Ordner'), 'INBOX');
    await userEvent.selectOptions(within(form).getByLabelText('Lebensbereich'), 'WORK');
    await userEvent.type(within(form).getByLabelText('Passwort'), 'pw');
    await userEvent.click(within(form).getByRole('button', { name: 'Speichern' }));

    // then
    await waitFor(() => {
      expect(andyMail.PUT).toHaveBeenCalledWith('/settings/mail/accounts/{name}', {
        params: { path: { name: 'private' } },
        body: { username: 'me@y', host: 'imap.y', port: 993, folder: 'INBOX', area: 'WORK' },
      });
    });
    await waitFor(() => {
      expect(andyMail.PUT).toHaveBeenCalledWith('/settings/secrets/{name}', {
        params: { path: { name: 'mail.private' } },
        body: { value: 'pw' },
      });
    });
    await waitFor(() => {
      expect(within(form).getByLabelText('Name')).toHaveValue('');
    });
  });

  it('that an invalid account should result into a hint and no request', async () => {
    // given
    const { andyMail } = await renderPage();
    const form = await screen.findByRole('form', { name: 'Postfach einrichten' });

    // when
    await userEvent.type(within(form).getByLabelText('Name'), 'bad name');
    await userEvent.click(within(form).getByRole('button', { name: 'Speichern' }));

    // then
    expect(within(form).getByRole('alert')).toHaveTextContent('Bitte Name, Benutzer, Server, Port und Ordner prüfen.');
    expect(andyMail.PUT).not.toHaveBeenCalled();

    // when: a good name but a port out of range
    await userEvent.clear(within(form).getByLabelText('Name'));
    await userEvent.type(within(form).getByLabelText('Name'), 'ok');
    await userEvent.type(within(form).getByLabelText('Benutzer (Adresse)'), 'u');
    await userEvent.type(within(form).getByLabelText('IMAP-Server'), 'h');
    await userEvent.clear(within(form).getByLabelText('Port'));
    await userEvent.type(within(form).getByLabelText('Port'), '70000');
    await userEvent.click(within(form).getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyMail.PUT).not.toHaveBeenCalled();
  });

  it('that editing, testing and deleting an account should use its name', async () => {
    // given
    const { andyMail } = await renderPage();
    await screen.findByText('work');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'work bearbeiten' }));

    // then
    const form = screen.getByRole('form', { name: 'Postfach einrichten' });
    expect(within(form).getByLabelText('Name')).toHaveValue('work');
    expect(within(form).getByLabelText('IMAP-Server')).toHaveValue('imap.x');
    expect(within(form).getByLabelText('Lebensbereich')).toHaveValue('WORK');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'work testen' }));
    await userEvent.click(screen.getByRole('button', { name: 'work löschen' }));

    // then
    await waitFor(() => {
      expect(andyMail.POST).toHaveBeenCalledWith('/settings/mail/accounts/{name}/test', {
        params: { path: { name: 'work' } },
      });
    });
    expect(await screen.findByText('Die Verbindung funktioniert.')).toBeInTheDocument();
    await waitFor(() => {
      expect(andyMail.DELETE).toHaveBeenCalledWith('/settings/mail/accounts/{name}', {
        params: { path: { name: 'work' } },
      });
    });
  });

  it('that setting up and removing a directory should call the mail service', async () => {
    // given
    const { andyMail } = await renderPage();
    const form = await screen.findByRole('form', { name: 'Eingangsordner einrichten' });

    // when
    await userEvent.click(within(form).getByRole('button', { name: 'Speichern' }));

    // then
    expect(within(form).getByRole('alert')).toBeInTheDocument();

    // when
    await userEvent.type(within(form).getByLabelText('Name'), 'inbox');
    await userEvent.type(within(form).getByLabelText('Pfad'), ' /mail ');
    await userEvent.selectOptions(within(form).getByLabelText('Lebensbereich'), 'WORK');
    await userEvent.click(within(form).getByRole('button', { name: 'Speichern' }));
    await userEvent.click(screen.getByRole('button', { name: 'Ordner outlook entfernen' }));

    // then
    await waitFor(() => {
      expect(andyMail.PUT).toHaveBeenCalledWith('/settings/mail/directories/{name}', {
        params: { path: { name: 'inbox' } },
        body: { path: '/mail', area: 'WORK' },
      });
    });
    await waitFor(() => {
      expect(andyMail.DELETE).toHaveBeenCalledWith('/settings/mail/directories/{name}', {
        params: { path: { name: 'outlook' } },
      });
    });
  });

  it('that empty settings should result into hints', async () => {
    // when
    await renderPage({ items: [] }, { accounts: [], directories: [] });

    // then
    expect(await screen.findByText('Es ist kein Postfach eingerichtet.')).toBeInTheDocument();
    expect(screen.getByText('Es ist kein Eingangsordner eingerichtet.')).toBeInTheDocument();
  });

  it('that a failed load or change should result into a message and a retry', async () => {
    // given
    const { andyMail } = await renderPage();
    await screen.findByText('work');
    andyMail.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });
    andyMail.DELETE.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'work löschen' }));

    // then
    expect(await screen.findByText('Die Änderung konnte nicht gespeichert werden.')).toBeInTheDocument();
    expect(await screen.findByText('Die Einstellungen konnten nicht geladen werden.')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    await waitFor(() => {
      expect(screen.queryByText('Die Einstellungen konnten nicht geladen werden.')).not.toBeInTheDocument();
    });
  });

  it('that settings the service refuses should stay in the forms', async () => {
    // given
    const { andyCore, andyMail } = await renderPage();
    const refused = { data: undefined, error: undefined, response: new Response(null, { status: 400 }) } as never;
    andyCore.PUT.mockResolvedValueOnce(refused);
    andyMail.PUT.mockResolvedValueOnce(refused).mockResolvedValueOnce(refused);
    const personal = await screen.findByRole('form', { name: 'KI für Privat' });
    const account = screen.getByRole('form', { name: 'Postfach einrichten' });
    const directory = screen.getByRole('form', { name: 'Eingangsordner einrichten' });

    // when
    await userEvent.type(within(personal).getByLabelText('Modell'), 'llama');
    await userEvent.click(within(personal).getByRole('button', { name: 'Speichern' }));
    await userEvent.type(within(account).getByLabelText('Name'), 'a');
    await userEvent.type(within(account).getByLabelText('Benutzer (Adresse)'), 'u');
    await userEvent.type(within(account).getByLabelText('IMAP-Server'), 'h');
    await userEvent.click(within(account).getByRole('button', { name: 'Speichern' }));
    await userEvent.type(within(directory).getByLabelText('Name'), 'd');
    await userEvent.type(within(directory).getByLabelText('Pfad'), '/d');
    await userEvent.click(within(directory).getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findAllByText('Die Änderung konnte nicht gespeichert werden.')).not.toHaveLength(0);
    expect(within(personal).getByLabelText('Modell')).toHaveValue('llama');
    expect(within(account).getByLabelText('Name')).toHaveValue('a');
    expect(within(directory).getByLabelText('Name')).toHaveValue('d');
  });

  it('that a failing test of an account should result into the reason', async () => {
    // given
    const { andyMail } = await renderPage();
    andyMail.POST.mockResolvedValueOnce({
      data: { ok: false, message: 'authentication failed' },
      error: undefined,
      response: new Response(),
    });
    await screen.findByText('work');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'work testen' }));

    // then
    expect(await screen.findByText('Die Verbindung schlägt fehl: authentication failed')).toBeInTheDocument();
  });
});
