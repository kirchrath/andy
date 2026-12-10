import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { TargetDto } from '../api';
import { fakeRootStore, renderApp, TARGET } from '../test';

function failure(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

const GOOGLE: TargetDto = {
  ...TARGET,
  id: 'target-2',
  type: 'GOOGLE_TASKS',
  name: 'Google tasks',
  passwordSet: false,
  paused: true,
};

describe('TargetsPage', () => {
  it('that opening the targets should result into the list with state and tabs', async () => {
    // given
    const fakes = fakeRootStore(undefined, { targetList: { items: [TARGET, GOOGLE] } });

    // when
    await renderApp('/settings/targets', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('link', { name: 'Home calendar' })).toHaveAttribute(
      'href',
      '/settings/targets/target-1',
    );
    expect(screen.getByText('Kalender (CalDAV) · Aufgaben')).toBeInTheDocument();
    expect(screen.getByText('Google Aufgaben · Aufgaben · nicht verbunden · pausiert')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ziele' })).toHaveClass('active');
    expect(screen.getByRole('link', { name: /Neues Ziel/ })).toHaveAttribute('href', '/settings/targets/new');
  });

  it('that no targets should result into a hint and a failing load into a retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { targetList: { items: [] } });
    fakes.andyTarget.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/targets', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByText('Noch keine Ziele.')).toBeInTheDocument();
  });

  it('that a failed test should result into a failure without message', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyTarget.POST.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/targets', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Testen' }));

    // then
    expect(await screen.findByRole('status')).toHaveTextContent('Verbindung fehlgeschlagen.');
  });

  it('that testing and connecting should result into requests and a failed connection into an error', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      targetList: { items: [GOOGLE, { ...GOOGLE, id: 'target-3', passwordSet: true }] },
    });
    await renderApp('/settings/targets', { rootStore: fakes.rootStore });

    // when
    await userEvent.click((await screen.findAllByRole('button', { name: 'Testen' }))[0] as HTMLElement);

    // then
    expect(await screen.findByRole('status')).toHaveTextContent('Verbindung ok. Connected');
    expect(screen.getByRole('button', { name: 'Neu verbinden' })).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verbinden' }));

    // then
    expect(fakes.andyTarget.POST).toHaveBeenCalledWith('/targets/{id}/connect', {
      params: { path: { id: 'target-2' } },
    });

    // given
    fakes.andyTarget.POST.mockResolvedValueOnce(failure(400));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verbinden' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Das hat nicht geklappt');
  });
});

describe('TargetNewPage', () => {
  it('that a CalDAV target should be created with its credentials', async () => {
    // given
    const fakes = fakeRootStore();
    const { router } = await renderApp('/settings/targets/new', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByLabelText('Übertragen werden'), 'TASK');
    await userEvent.type(screen.getByLabelText('Name'), ' Calendar ');
    await userEvent.type(screen.getByLabelText('Adresse (https)'), 'https://cal.example.org/anna');
    await userEvent.type(screen.getByLabelText('Benutzername'), 'anna');
    await userEvent.type(screen.getByLabelText('Passwort oder Token'), 'secret');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyTarget.POST).toHaveBeenCalledWith('/targets', {
      body: {
        type: 'CALDAV',
        kind: 'TASK',
        name: 'Calendar',
        url: 'https://cal.example.org/anna',
        username: 'anna',
        password: 'secret',
      },
    });
    expect(await screen.findByRole('link', { name: 'Home calendar' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/settings/targets');
  });

  it('that choosing Google should result into the kinds of the type and no credentials', async () => {
    // given
    const fakes = fakeRootStore();
    await renderApp('/settings/targets/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.selectOptions(screen.getByLabelText('Art des Ziels'), 'GOOGLE_TASKS');
    await userEvent.type(screen.getByLabelText('Name'), 'Tasks');

    // then
    expect(screen.getByLabelText('Übertragen werden')).toHaveValue('TASK');
    expect(screen.queryByLabelText('Adresse (https)')).toBeNull();
    expect(screen.getByText(/erlaubst du Andy den Zugriff/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyTarget.POST).toHaveBeenCalledWith('/targets', {
      body: { type: 'GOOGLE_TASKS', kind: 'TASK', name: 'Tasks' },
    });
  });

  it('that a missing name should result into a hint and a refusal into a notice', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyTarget.POST.mockResolvedValueOnce(failure(400));
    const { router } = await renderApp('/settings/targets/new', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib einen Namen ein.')).toBeInTheDocument();
    expect(fakes.andyTarget.POST).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Name'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Andy konnte das Ziel nicht annehmen');
    expect(router.state.location.pathname).toBe('/settings/targets/new');
  });
});

describe('TargetEditPage', () => {
  it('that opening a target should result into its data and fixed type and kind', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/targets/target-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Name')).toHaveValue('Home calendar');
    expect(screen.getByLabelText('Art des Ziels')).toBeDisabled();
    expect(screen.getByLabelText('Übertragen werden')).toBeDisabled();
    expect(screen.getByLabelText('Adresse (https)')).toHaveValue('https://cal.example.org/anna');
    expect(screen.getByText(/Ein Passwort ist gespeichert/)).toBeInTheDocument();
  });

  it('that pausing and saving should result into an update with the loaded version', async () => {
    // given
    const fakes = fakeRootStore();
    const { router } = await renderApp('/settings/targets/target-1', { rootStore: fakes.rootStore });
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Übertragung pausieren' }));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyTarget.PUT).toHaveBeenCalledWith('/targets/{id}', {
      params: { path: { id: 'target-1' } },
      body: {
        name: 'Home calendar',
        paused: true,
        version: 1,
        url: 'https://cal.example.org/anna',
        username: 'anna',
      },
    });
    expect(await screen.findByRole('link', { name: /Neues Ziel/ })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/settings/targets');
  });

  it('that a refused update should stay on the page and deleting should need a confirmation', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyTarget.PUT.mockResolvedValueOnce(failure(409));
    const { router } = await renderApp('/settings/targets/target-1', { rootStore: fakes.rootStore });
    await screen.findByLabelText('Name');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('inzwischen geändert');

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(fakes.andyTarget.DELETE).toHaveBeenCalledWith('/targets/{id}', { params: { path: { id: 'target-1' } } });
    await screen.findByRole('link', { name: /Neues Ziel/ });
    expect(router.state.location.pathname).toBe('/settings/targets');
  });

  it('that a Google target should result into no credentials and an unknown one into not found', async () => {
    // given
    const fakes = fakeRootStore(undefined, { targetList: { items: [GOOGLE] } });
    await renderApp('/settings/targets/target-2', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Name')).toHaveValue('Google tasks');
    expect(screen.queryByLabelText('Adresse (https)')).toBeNull();
    expect(screen.queryByText(/Ein Passwort ist gespeichert/)).toBeNull();
  });

  it('that an unknown target should result into a not found message', async () => {
    // when
    await renderApp('/settings/targets/missing');

    // then
    expect(await screen.findByRole('heading', { name: 'Ziel nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyTarget.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/settings/targets/target-1', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByLabelText('Name')).toHaveValue('Home calendar');
  });

  it('that a target without optional fields should result into empty fields', async () => {
    // given
    const bare: TargetDto = { ...TARGET, id: 'target-9', passwordSet: false };
    delete bare.url;
    delete bare.username;
    const fakes = fakeRootStore(undefined, { targetList: { items: [bare] } });

    // when
    await renderApp('/settings/targets/target-9', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Adresse (https)')).toHaveValue('');
    expect(screen.queryByText(/Ein Passwort ist gespeichert/)).toBeNull();
  });
});
