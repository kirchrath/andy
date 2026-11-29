import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { fakeRootStore, renderApp } from '../test';

function created(id: string) {
  return { data: { id }, error: undefined, response: new Response(null, { status: 201 }) } as never;
}

function failed(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

function areaChip(name: string): HTMLElement {
  return within(screen.getByRole('group', { name: 'Lebensbereich' })).getByRole('button', { name });
}

async function renderPage() {
  const fakes = fakeRootStore();
  const rendered = await renderApp('/projects/new', { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

describe('ProjectNewPage', () => {
  it('that creating a project should result into a request and its detail page', async () => {
    // given
    const { lunaProject, router } = await renderPage();
    lunaProject.POST.mockResolvedValueOnce(created('new-project'));

    // when
    await userEvent.type(screen.getByLabelText('Name'), ' Move ');
    await userEvent.type(screen.getByLabelText('Beschreibung (optional)'), 'Flat in Cologne');
    await userEvent.click(areaChip('Beruflich'));
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects', {
      body: { name: 'Move', area: 'WORK', description: 'Flat in Cologne' },
    });
    expect(router.state.location.pathname).toBe('/projects/new-project');
  });

  it('that an area is preselected and a project without description should result into a request without it', async () => {
    // given
    const { lunaProject } = await renderPage();
    lunaProject.POST.mockResolvedValueOnce(created('p'));
    expect(areaChip('Privat')).toHaveAttribute('aria-pressed', 'true');

    // when
    await userEvent.type(screen.getByLabelText('Name'), 'Taxes');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(lunaProject.POST).toHaveBeenCalledWith('/projects', { body: { name: 'Taxes', area: 'PERSONAL' } });
  });

  it('that no name should result into a hint and no request', async () => {
    // given
    const { lunaProject } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(screen.getByText('Bitte gib einen Namen ein.')).toBeInTheDocument();
    expect(lunaProject.POST).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Name'), 'a');

    // then
    expect(screen.queryByText('Bitte gib einen Namen ein.')).toBeNull();
  });

  it('that a taken name should result into a hint at the field', async () => {
    // given
    const { lunaProject } = await renderPage();
    lunaProject.POST.mockResolvedValueOnce(failed(409));

    // when
    await userEvent.type(screen.getByLabelText('Name'), 'Move');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(await screen.findByText('Dieses Projekt gibt es in diesem Bereich schon.')).toBeInTheDocument();
  });

  it('that invalid and failing requests should result into error messages', async () => {
    // given
    const { lunaProject } = await renderPage();
    lunaProject.POST.mockResolvedValueOnce(failed(400));
    await userEvent.type(screen.getByLabelText('Name'), 'Move');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));
    expect(await screen.findByText(/Luna konnte das Projekt nicht annehmen/)).toBeInTheDocument();
    lunaProject.POST.mockResolvedValueOnce(failed(500));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(await screen.findByText(/Anlegen fehlgeschlagen/)).toBeInTheDocument();
  });

  it('that cancelling should result into the list of projects', async () => {
    // given
    const { router } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('link', { name: 'Abbrechen' }));

    // then
    expect(router.state.location.pathname).toBe('/projects');
  });

  it('that a shown area should result into this area preselected', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.rootStore.lifeAreaStore.changeFilter('WORK');

    // when
    await renderApp('/projects/new', { rootStore: fakes.rootStore });

    // then
    expect(areaChip('Beruflich')).toHaveAttribute('aria-pressed', 'true');
  });
});
