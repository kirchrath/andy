import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ProjectDto, ProjectDataDto } from '../api';
import { fakeRootStore, PROJECT, renderApp } from '../test';

type ProjectResponse = Awaited<ReturnType<ReturnType<typeof fakeRootStore>['lunaProject']['PUT']>>;

function response(project: ProjectDto | undefined, status = 200): ProjectResponse {
  return { data: project, error: undefined, response: new Response(null, { status }) };
}

function withStatus(status: ProjectDataDto['status']): ProjectDto {
  return { ...PROJECT, data: { ...PROJECT.data, status } };
}

async function renderLoaded(project: ProjectDto = PROJECT) {
  const fakes = fakeRootStore(undefined, { project });
  const rendered = await renderApp('/projects/project-1', { rootStore: fakes.rootStore });
  await screen.findByRole('heading', { level: 1, name: project.data.name });
  return { ...fakes, ...rendered };
}

describe('ProjectDetailPage', () => {
  it('that opening a project should result into its data and the elements of the project', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      project: PROJECT,
      taskList: {
        items: [
          { id: 't1', title: 'Order boxes' },
          { id: 't2', title: 'Book van' },
        ] as never,
        totalPages: 1,
        totalCount: 12,
      },
      noteList: { items: [{ id: 'n1', title: 'Checklist' }] as never, totalPages: 1, totalCount: 1 },
    });

    // when
    await renderApp('/projects/project-1', { rootStore: fakes.rootStore });
    await screen.findByRole('heading', { level: 1, name: 'Move' });

    // then
    expect(fakes.lunaProject.GET).toHaveBeenCalledWith('/projects/{id}', { params: { path: { id: 'project-1' } } });
    expect(screen.getByLabelText('Name')).toHaveValue('Move');
    expect(screen.getByLabelText('Beschreibung (optional)')).toHaveValue('Flat in Cologne');
    expect(screen.getByText('Bereich: Privat')).toBeInTheDocument();
    expect(await screen.findByRole('heading', { level: 3, name: 'Aufgaben (12)' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Order boxes' })).toHaveAttribute('href', '/tasks/t1');
    expect(screen.getByRole('link', { name: 'Checklist' })).toHaveAttribute('href', '/notes/n1');
    expect(screen.getByText('… und 10 weitere')).toBeInTheDocument();
  });

  it('that a project without elements should result into a hint', async () => {
    // when
    await renderLoaded();

    // then
    expect(await screen.findByText('Noch keine Elemente in diesem Projekt.')).toBeInTheDocument();
  });

  it('that failing elements should result into an error hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { project: PROJECT });
    fakes.lunaTask.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await renderApp('/projects/project-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Die Elemente konnten nicht geladen werden.')).toBeInTheDocument();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { lunaProject } = await renderLoaded();
    lunaProject.PUT.mockResolvedValueOnce(
      response({ data: { ...PROJECT.data, name: 'Move 2026' }, audit: { ...PROJECT.audit, version: 3 } }),
    );

    // when
    await userEvent.clear(screen.getByLabelText('Name'));
    await userEvent.type(screen.getByLabelText('Name'), ' Move 2026 ');
    await userEvent.clear(screen.getByLabelText('Beschreibung (optional)'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(lunaProject.PUT).toHaveBeenCalledWith('/projects/{id}', {
      params: { path: { id: 'project-1' } },
      body: { name: 'Move 2026', version: 2 },
    });
    expect(await screen.findByRole('heading', { level: 1, name: 'Move 2026' })).toBeInTheDocument();
  });

  it('that saving without a name should result into a hint and no update', async () => {
    // given
    const { lunaProject } = await renderLoaded();

    // when
    await userEvent.clear(screen.getByLabelText('Name'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib einen Namen ein.')).toBeInTheDocument();
    expect(lunaProject.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Name')).toHaveValue('Move');
    expect(screen.queryByText('Bitte gib einen Namen ein.')).toBeNull();
  });

  it('that a conflict should result into a hint that reloads the current version', async () => {
    // given
    const { lunaProject } = await renderLoaded();
    lunaProject.PUT.mockResolvedValueOnce(response(undefined, 409));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    const hint = await screen.findByText('Das Projekt wurde inzwischen geändert oder der Name ist schon vergeben.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

    // then
    expect(hint).not.toBeInTheDocument();
  });

  it('that invalid and failing saves should result into error messages', async () => {
    // given
    const { lunaProject } = await renderLoaded();
    lunaProject.PUT.mockResolvedValueOnce(response(undefined, 400));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(await screen.findByText(/Luna konnte die Änderungen nicht annehmen/)).toBeInTheDocument();
    lunaProject.PUT.mockResolvedValueOnce(response(undefined, 500));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(/Speichern fehlgeschlagen/)).toBeInTheDocument();
  });

  it('that archiving and reactivating should result into requests to the matching endpoints', async () => {
    // given
    const { lunaProject } = await renderLoaded();
    lunaProject.POST.mockResolvedValueOnce(response(withStatus('ARCHIVED')));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Archivieren' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/archive', {
      params: { path: { id: 'project-1' } },
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Wieder aktivieren' }));
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/reactivate', {
      params: { path: { id: 'project-1' } },
    });
  });

  it('that an archived project should result into a form that cannot be edited', async () => {
    // when
    await renderLoaded(withStatus('ARCHIVED'));

    // then
    expect(screen.getByLabelText('Name')).toBeDisabled();
    expect(screen.queryByRole('button', { name: 'Speichern' })).toBeNull();
    expect(screen.getByText(/Archivierte Projekte lassen sich nicht umbenennen/)).toBeInTheDocument();
  });

  it('that a proposal should result into a form to confirm or reject it', async () => {
    // given
    const { lunaProject } = await renderLoaded(withStatus('PROPOSED'));
    lunaProject.POST.mockResolvedValueOnce(response(withStatus('ACTIVE')));

    expect(screen.getByText(/Dieses Projekt hat Luna vorgeschlagen/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Bestätigen' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/confirm', {
      params: { path: { id: 'project-1' } },
    });
    expect(await screen.findByRole('button', { name: 'Archivieren' })).toBeInTheDocument();
  });

  it('that rejecting a proposal and a rejected project should result into no further actions', async () => {
    // given
    const { lunaProject } = await renderLoaded(withStatus('PROPOSED'));
    lunaProject.POST.mockResolvedValueOnce(response(withStatus('REJECTED')));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Ablehnen' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/reject', {
      params: { path: { id: 'project-1' } },
    });
    const buttons = await screen.findByText('Abgelehnt', { selector: '.tag' });
    expect(buttons).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Archivieren' })).toBeNull();
    expect(within(document.body).queryByRole('button', { name: 'Bestätigen' })).toBeNull();
  });

  it('that a failed status change should result into an error', async () => {
    // given
    const { lunaProject } = await renderLoaded();
    lunaProject.POST.mockResolvedValueOnce(response(undefined, 409));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Archivieren' }));

    // then
    expect(await screen.findByText(/Der Status konnte nicht geändert werden/)).toBeInTheDocument();
  });

  it('that an unknown project should result into a not found hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { project: null });

    // when
    await renderApp('/projects/unknown', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('heading', { name: 'Projekt nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { project: PROJECT });
    fakes.lunaProject.GET.mockRejectedValueOnce(new Error('offline'));
    await renderApp('/projects/project-1', { rootStore: fakes.rootStore });
    const message = await screen.findByText('Das Projekt konnte nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: 'Move' })).toBeInTheDocument();
    expect(message).not.toBeInTheDocument();
  });

  it('that loading should result into a progress bar', async () => {
    // given
    const fakes = fakeRootStore(undefined, { project: PROJECT });
    fakes.lunaProject.GET.mockReturnValueOnce(new Promise(() => undefined) as never);

    // when
    await renderApp('/projects/project-1', { rootStore: fakes.rootStore });

    // then
    expect(screen.getByRole('progressbar', { name: 'Projekt bearbeiten' })).toBeInTheDocument();
  });

  it('that a project without description should result into an empty field that discarding restores', async () => {
    // given
    await renderLoaded({ ...PROJECT, data: { name: 'Move', status: 'ACTIVE', area: 'PERSONAL' } });

    // when
    await userEvent.type(screen.getByLabelText('Beschreibung (optional)'), 'text');
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Beschreibung (optional)')).toHaveValue('');
  });
});
