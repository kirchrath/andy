import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ProjectListDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

const LIST: ProjectListDto = {
  totalPages: 2,
  totalCount: 21,
  items: [
    {
      id: 'move',
      name: 'Move',
      description: 'Flat in Cologne',
      status: 'ACTIVE',
      area: 'PERSONAL',
      createdDate: '2026-11-26T13:00:00Z',
    },
    { id: 'relaunch', name: 'Relaunch', status: 'PROPOSED', area: 'WORK', createdDate: '2026-11-27T13:00:00Z' },
    { id: 'taxes', name: 'Taxes', status: 'ARCHIVED', area: 'PERSONAL', createdDate: '2026-11-20T13:00:00Z' },
  ],
};

async function renderPage(projectList: ProjectListDto = LIST) {
  const fakes = fakeRootStore(undefined, { projectList });
  const rendered = await renderApp('/projects', { rootStore: fakes.rootStore });
  await screen.findByText('Flat in Cologne');
  return { ...fakes, ...rendered };
}

function entry(name: string): HTMLElement {
  const item = screen.getByText(name, { selector: '.element-title' }).closest('li');
  if (item === null) {
    throw new Error(`no entry for ${name}`);
  }
  return item;
}

describe('ProjectListPage', () => {
  it('that opening the projects should result into the active projects with description and links', async () => {
    // when
    const { lunaProject } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Projekte' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Neues Projekt' })).toHaveAttribute('href', '/projects/new');
    expect(screen.getByRole('button', { name: 'Aktiv' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('21 aktiv')).toBeInTheDocument();
    expect(lunaProject.GET).toHaveBeenCalledWith('/projects', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE' } },
    });
    expect(within(entry('Move')).getByRole('link')).toHaveAttribute('href', '/projects/move');
    expect(entry('Taxes')).toHaveClass('is-archived');
    expect(within(entry('Taxes')).getByText('Archiviert')).toBeInTheDocument();
    expect(within(entry('Move')).queryByText('Aktiv')).toBeNull();
  });

  it('that proposals should result into a notice that shows them', async () => {
    // given
    const { lunaProject } = await renderPage();
    expect(await screen.findByText('1 Vorschläge von Luna warten auf deine Entscheidung.')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Anzeigen' }));

    // then
    expect(lunaProject.GET).toHaveBeenLastCalledWith('/projects', {
      params: { query: { page: 0, size: 20, status: 'PROPOSED' } },
    });
    expect(screen.queryByText('1 Vorschläge von Luna warten auf deine Entscheidung.')).toBeNull();
  });

  it('that confirming and rejecting a proposal should result into requests to the matching endpoints', async () => {
    // given
    const { lunaProject } = await renderPage();

    // when
    await userEvent.click(within(entry('Relaunch')).getByRole('button', { name: 'Bestätigen' }));
    await userEvent.click(within(entry('Relaunch')).getByRole('button', { name: 'Ablehnen' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/confirm', { params: { path: { id: 'relaunch' } } });
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects/{id}/reject', { params: { path: { id: 'relaunch' } } });
    expect(within(entry('Move')).queryByRole('button', { name: 'Bestätigen' })).toBeNull();
  });

  it('that a failing confirmation should result into an error hint', async () => {
    // given
    const { lunaProject } = await renderPage();
    lunaProject.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await userEvent.click(within(entry('Relaunch')).getByRole('button', { name: 'Bestätigen' }));

    // then
    expect(
      await screen.findByText('Die Aktion ist fehlgeschlagen. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
  });

  it('that choosing all projects and loading more should result into the matching requests', async () => {
    // given
    const { lunaProject } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Alle' }));
    await userEvent.click(screen.getByRole('button', { name: 'Mehr laden' }));

    // then
    expect(lunaProject.GET).toHaveBeenCalledWith('/projects', { params: { query: { page: 0, size: 20 } } });
    expect(lunaProject.GET).toHaveBeenLastCalledWith('/projects', { params: { query: { page: 0, size: 20 } } });
  });

  it('that no projects should result into a hint for the filter', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: { items: [], totalPages: 0, totalCount: 0 } });

    // when
    await renderApp('/projects', { rootStore: fakes.rootStore });

    // then
    expect(
      await screen.findByText('Keine aktiven Projekte. Lege eines an oder warte auf Vorschläge von Luna.'),
    ).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.lunaProject.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/projects', { rootStore: fakes.rootStore });
    const message = await screen.findByText('Die Projekte konnten nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(message).not.toBeInTheDocument();
  });

  it('that an interrupted live connection should result into a hint and leaving into a closed connection', async () => {
    // given
    const { projectPush, unmount } = await renderPage();

    // when
    act(() => {
      projectPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByText('Live-Aktualisierung unterbrochen – Luna verbindet sich neu.')).toBeInTheDocument();

    // when
    unmount();

    // then
    await waitFor(() => {
      expect(projectPush.close).toHaveBeenCalled();
    });
  });
});
