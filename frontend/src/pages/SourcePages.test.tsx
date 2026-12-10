import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { SourceDto } from '../api';
import { fakeRootStore, renderApp, SOURCE } from '../test';

function failure(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

const GMAIL: SourceDto = {
  ...SOURCE,
  id: 'source-2',
  type: 'MAIL_GMAIL',
  name: 'Gmail',
  username: 'anna@example.org',
  passwordSet: false,
};

describe('SourcesPage', () => {
  it('that opening the settings should result into the sources with the tabs', async () => {
    // given
    const fakes = fakeRootStore(undefined, { sourceList: { items: [SOURCE, GMAIL] } });

    // when
    const { router } = await renderApp('/settings', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('link', { name: 'Private mail' })).toHaveAttribute(
      'href',
      '/settings/sources/source-1',
    );
    expect(router.state.location.pathname).toBe('/settings/sources');
    expect(screen.getByText('E-Mail (IMAP) · anna')).toBeInTheDocument();
    expect(screen.getByText('E-Mail (Gmail) · anna@example.org · nicht verbunden')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Quellen' })).toHaveClass('active');
    expect(screen.getByRole('link', { name: /Neue Quelle/ })).toHaveAttribute('href', '/settings/sources/new');
  });

  it('that no sources should result into a hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { sourceList: { items: [] } });

    // when
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Noch keine Quellen.')).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySource.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('link', { name: 'Private mail' })).toBeInTheDocument();
  });

  it('that testing should result into the answer of the source', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Testen' }));

    // then
    expect(await screen.findByRole('status')).toHaveTextContent('Verbindung ok. Connected');
    expect(fakes.andySource.POST).toHaveBeenCalledWith('/sources/{id}/test', {
      params: { path: { id: 'source-1' } },
    });
  });

  it('that a failed test should result into a failure without message', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySource.POST.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Testen' }));

    // then
    expect(await screen.findByRole('status')).toHaveTextContent('Verbindung fehlgeschlagen.');
  });

  it('that connecting a provider source should result into a request for the consent address', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      sourceList: { items: [GMAIL, { ...GMAIL, id: 'source-3', passwordSet: true }] },
    });
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // when
    await userEvent.click((await screen.findAllByRole('button', { name: 'Verbinden' }))[0] as HTMLElement);

    // then
    expect(fakes.andySource.POST).toHaveBeenCalledWith('/sources/{id}/connect', {
      params: { path: { id: 'source-2' } },
    });
    expect(screen.getByRole('button', { name: 'Neu verbinden' })).toBeInTheDocument();
  });

  it('that a failing connection should result into an error', async () => {
    // given
    const fakes = fakeRootStore(undefined, { sourceList: { items: [GMAIL] } });
    fakes.andySource.POST.mockResolvedValueOnce(failure(400));
    await renderApp('/settings/sources', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Verbinden' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Das hat nicht geklappt');
  });
});

describe('SourceNewPage', () => {
  it('that choosing an IMAP source should result into its fields and a created source', async () => {
    // given
    const fakes = fakeRootStore();
    const { router } = await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await userEvent.type(await screen.findByLabelText('Name'), ' Work mail ');
    await userEvent.type(screen.getByLabelText('Server'), 'imap.example.org');
    await userEvent.type(screen.getByLabelText('Port (Standard 993)'), '1993');
    await userEvent.type(screen.getByLabelText('Postfach (Standard INBOX)'), 'Work');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'anna');
    await userEvent.type(screen.getByLabelText('Passwort oder Token'), 'secret');
    await userEvent.clear(screen.getByLabelText('Lesen ab'));
    await userEvent.type(screen.getByLabelText('Lesen ab'), '2026-02-01');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySource.POST).toHaveBeenCalledWith('/sources', {
      body: {
        type: 'MAIL_IMAP',
        name: 'Work mail',
        username: 'anna',
        since: '2026-02-01',
        host: 'imap.example.org',
        port: 1993,
        mailbox: 'Work',
        password: 'secret',
        excludedSenders: [],
        excludedSubjects: [],
        excludedTexts: [],
      },
    });
    expect(await screen.findByRole('link', { name: 'Private mail' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/settings/sources');
  });

  it('that the type should result into the matching fields', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.selectOptions(screen.getByLabelText('Art'), 'CALENDAR_CALDAV');

    // then
    expect(screen.getByLabelText('Adresse (https)')).toBeInTheDocument();
    expect(screen.queryByLabelText('Server')).toBeNull();
    expect(screen.getByLabelText('Passwort oder Token')).toBeInTheDocument();

    // when
    await userEvent.selectOptions(screen.getByLabelText('Art'), 'MAIL_GMAIL');

    // then
    expect(screen.queryByLabelText('Adresse (https)')).toBeNull();
    expect(screen.queryByLabelText('Passwort oder Token')).toBeNull();
    expect(screen.getByLabelText('Konto (E-Mail-Adresse)')).toBeInTheDocument();
    expect(screen.getByText(/erlaubst du Andy den Zugriff/)).toBeInTheDocument();
  });

  it('that a CalDAV source should be created with its address and without IMAP fields', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');
    await userEvent.selectOptions(screen.getByLabelText('Art'), 'CALENDAR_CALDAV');
    await userEvent.type(screen.getByLabelText('Name'), 'Calendar');
    await userEvent.type(screen.getByLabelText('Adresse (https)'), 'https://cal.example.org/anna');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'anna');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySource.POST).toHaveBeenCalledWith('/sources', {
      body: expect.objectContaining({
        type: 'CALENDAR_CALDAV',
        name: 'Calendar',
        url: 'https://cal.example.org/anna',
        username: 'anna',
      }) as unknown,
    });
  });

  it('that a provider source should be created with its account only', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');
    await userEvent.selectOptions(screen.getByLabelText('Art'), 'MAIL_GMAIL');
    await userEvent.type(screen.getByLabelText('Name'), 'Gmail');
    await userEvent.type(screen.getByLabelText('Konto (E-Mail-Adresse)'), 'anna@example.org');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    const [, request] = fakes.andySource.POST.mock.calls[0] as unknown as [string, { body: object }];
    expect(request.body).toEqual({
      type: 'MAIL_GMAIL',
      name: 'Gmail',
      username: 'anna@example.org',
      since: expect.stringMatching(/^\d{4}-\d{2}-\d{2}$/) as unknown,
      excludedSenders: [],
      excludedSubjects: [],
      excludedTexts: [],
    });
  });

  it('that the exclusions should be sent one text per line without blank lines', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');
    await userEvent.type(screen.getByLabelText('Name'), 'Mails');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'anna');
    await userEvent.type(screen.getByLabelText(/Absender ausschließen/), 'a@shop.de{Enter}{Enter} b@shop.de');
    await userEvent.type(screen.getByLabelText(/Betreff ausschließen/), 'Sale');
    await userEvent.type(screen.getByLabelText(/Text ausschließen/), 'abmelden');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    const [, request] = fakes.andySource.POST.mock.calls[0] as unknown as [string, { body: object }];
    expect(request.body).toMatchObject({
      excludedSenders: ['a@shop.de', 'b@shop.de'],
      excludedSubjects: ['Sale'],
      excludedTexts: ['abmelden'],
    });
  });

  it('that missing entries should result into hints and no request', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.clear(screen.getByLabelText('Lesen ab'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib einen Namen ein.')).toBeInTheDocument();
    expect(screen.getByText('Bitte gib ein, womit du dich anmeldest.')).toBeInTheDocument();
    expect(screen.getByText('Bitte wähle einen Tag.')).toBeInTheDocument();
    expect(fakes.andySource.POST).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Name'), 'x');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'x');
    await userEvent.type(screen.getByLabelText('Lesen ab'), '2026-02-01');

    // then
    expect(screen.queryByText('Bitte gib einen Namen ein.')).toBeNull();
    expect(screen.queryByText('Bitte gib ein, womit du dich anmeldest.')).toBeNull();
    expect(screen.queryByText('Bitte wähle einen Tag.')).toBeNull();
  });

  it('that a refused source should result into a notice and stay on the page', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySource.POST.mockResolvedValueOnce(failure(400));
    const { router } = await renderApp('/settings/sources/new', { rootStore: fakes.rootStore });
    await userEvent.type(await screen.findByLabelText('Name'), 'x');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'x');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Andy konnte die Quelle nicht annehmen');
    expect(router.state.location.pathname).toBe('/settings/sources/new');
  });
});

describe('SourceEditPage', () => {
  it('that opening a source should result into its data with a fixed type and a kept password hint', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/sources/source-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Name')).toHaveValue('Private mail');
    expect(screen.getByLabelText('Art')).toBeDisabled();
    expect(screen.getByLabelText('Server')).toHaveValue('imap.example.org');
    expect(screen.getByLabelText('Port (Standard 993)')).toHaveValue(993);
    expect(screen.getByLabelText('Passwort oder Token')).toHaveValue('');
    expect(screen.getByText(/Ein Passwort ist gespeichert/)).toBeInTheDocument();
  });

  it('that saving should result into an update with the loaded version and without an empty password', async () => {
    // given
    const fakes = fakeRootStore();
    const { router } = await renderApp('/settings/sources/source-1', { rootStore: fakes.rootStore });
    await userEvent.clear(await screen.findByLabelText('Name'));
    await userEvent.type(screen.getByLabelText('Name'), 'Renamed');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andySource.PUT).toHaveBeenCalledWith('/sources/{id}', {
      params: { path: { id: 'source-1' } },
      body: {
        name: 'Renamed',
        username: 'anna',
        version: 1,
        host: 'imap.example.org',
        port: 993,
        mailbox: 'INBOX',
        excludedSenders: ['news@shop.de'],
        excludedSubjects: [],
        excludedTexts: [],
      },
    });
    expect(await screen.findByRole('link', { name: 'Private mail' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/settings/sources');
  });

  it('that a refused update should stay on the page and deleting should need a confirmation', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySource.PUT.mockResolvedValueOnce(failure(409));
    const { router } = await renderApp('/settings/sources/source-1', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('inzwischen geändert');
    expect(router.state.location.pathname).toBe('/settings/sources/source-1');

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(fakes.andySource.DELETE).toHaveBeenCalledWith('/sources/{id}', { params: { path: { id: 'source-1' } } });
    await screen.findByRole('link', { name: /Neue Quelle/ });
    expect(router.state.location.pathname).toBe('/settings/sources');
  });

  it('that an unknown source should result into a not found message', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/sources/missing', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('heading', { name: 'Quelle nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andySource.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/sources/source-1', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByLabelText('Name')).toHaveValue('Private mail');
  });

  it('that a source without optional fields should result into empty fields', async () => {
    // given
    const bare: SourceDto = {
      id: 'source-9',
      type: 'MAIL_IMAP',
      name: 'Bare',
      username: 'u',
      passwordSet: false,
      since: '2026-01-01',
      excludedSenders: [],
      excludedSubjects: [],
      excludedTexts: [],
      skippedMails: 0,
      audit: SOURCE.audit,
    };
    const fakes = fakeRootStore(undefined, { sourceList: { items: [bare] } });

    // when
    await renderApp('/settings/sources/source-9', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Server')).toHaveValue('');
    expect(screen.queryByText(/Ein Passwort ist gespeichert/)).toBeNull();
  });
});
