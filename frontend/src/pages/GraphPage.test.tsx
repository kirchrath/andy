import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { GraphDto } from '../api';
import { fakeCytoscape, fakeRootStore, GRAPH, renderApp } from '../test';

async function renderPage(options: Parameters<typeof fakeRootStore>[1] = {}) {
  const fakes = fakeRootStore(undefined, options);
  const rendered = await renderApp('/graph', { rootStore: fakes.rootStore });
  await screen.findByText('7 Knoten, 3 Kanten');
  return { ...fakes, ...rendered };
}

describe('GraphPage', () => {
  it('that opening the page should result into the graph with its summary, controls and legend', async () => {
    // when
    const { andyGraph } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Graph' })).toBeInTheDocument();
    expect(andyGraph.GET).toHaveBeenCalledWith('/graph', { params: { query: { limit: 1000, all: false } } });
    expect(fakeCytoscape.add).toHaveBeenCalled();
    expect(screen.getByRole('group', { name: 'Anzeigen' })).toBeInTheDocument();
    expect(within(screen.getByRole('list', { name: 'Legende' })).getAllByRole('listitem')).toHaveLength(8);
    expect(screen.getByText('Ein Klick auf einen Knoten zeigt Einzelheiten.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Graph' })).toHaveAttribute('href', '/graph');
  });

  it('that toggling a kind should result into a reload for the kinds', async () => {
    // given
    const { andyGraph } = await renderPage();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Tage' }));

    // then
    await waitFor(() => {
      expect(andyGraph.GET).toHaveBeenLastCalledWith('/graph', {
        params: {
          query: expect.objectContaining({
            kind: ['TASK', 'NOTE', 'APPOINTMENT', 'CONTRACT', 'INVOICE', 'PROJECT', 'TAG'],
          }) as unknown,
        },
      });
    });
    expect(screen.getByRole('button', { name: 'Tage' })).toHaveAttribute('aria-pressed', 'false');
  });

  it('that the filters for project, tag, period and finished elements should result into reloads', async () => {
    // given
    const { andyGraph } = await renderPage({
      taskTags: ['urgent'],
      noteTags: ['home'],
      projectList: {
        items: [{ id: 'move', name: 'Move', status: 'ACTIVE' }],
        totalPages: 1,
        totalCount: 1,
      },
    });
    const query = () =>
      (andyGraph.GET.mock.calls.at(-1) as unknown as [string, { params: { query: Record<string, unknown> } }])[1].params
        .query;

    // when
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');
    await waitFor(() => {
      expect(query()).toMatchObject({ project: 'move' });
    });
    const tag = screen.getByRole('combobox', { name: 'Tag' });
    await waitFor(() => {
      expect(
        within(tag)
          .getAllByRole('option')
          .map((option) => option.textContent),
      ).toEqual(['Alle Tags', 'home', 'urgent']);
    });
    await userEvent.selectOptions(tag, 'urgent');
    await waitFor(() => {
      expect(query()).toMatchObject({ tag: 'urgent' });
    });
    await userEvent.selectOptions(tag, 'Alle Tags');
    await userEvent.type(screen.getByLabelText('Von'), '2026-12-01');
    await userEvent.type(screen.getByLabelText('Bis'), '2026-12-31');
    await userEvent.click(screen.getByRole('checkbox', { name: 'Auch erledigte, archivierte und vergangene' }));

    // then
    await waitFor(() => {
      expect(query()).toMatchObject({ project: 'move', from: '2026-12-01', to: '2026-12-31', all: true });
    });
    expect(query()).not.toHaveProperty('tag');
  });

  it('that the number of nodes should be kept within the allowed range when the field is left or sent', async () => {
    // given
    const { andyGraph } = await renderPage();
    const field = screen.getByLabelText('Knoten (100–100000)');

    // when
    await userEvent.clear(field);
    await userEvent.type(field, '5');
    await userEvent.tab();

    // then
    await waitFor(() => {
      expect(field).toHaveValue(100);
    });
    expect(andyGraph.GET).toHaveBeenLastCalledWith('/graph', {
      params: { query: expect.objectContaining({ limit: 100 }) as unknown },
    });

    // when
    await userEvent.clear(field);
    await userEvent.type(field, '2000{Enter}');

    // then
    await waitFor(() => {
      expect(andyGraph.GET).toHaveBeenLastCalledWith('/graph', {
        params: { query: expect.objectContaining({ limit: 2000 }) as unknown },
      });
    });
  });

  it('that a tap on a node should result into its details with a link and a tap on the background into none', async () => {
    // given
    await renderPage();

    // when
    fakeCytoscape.tapNode('task-1');

    // then
    const info = await screen.findByRole('region', { name: 'Ausgewählter Knoten' });
    expect(within(info).getByRole('heading', { name: 'Pay the electricity bill' })).toBeInTheDocument();
    expect(within(info).getByText(/Aufgaben · OPEN/)).toBeInTheDocument();
    expect(within(info).getByRole('link', { name: 'Details öffnen' })).toHaveAttribute('href', '/tasks/task-1');
    expect(within(info).queryByRole('button', { name: 'Nach diesem filtern' })).toBeNull();

    // when
    fakeCytoscape.tapBackground();

    // then
    await waitFor(() => {
      expect(screen.queryByRole('region', { name: 'Ausgewählter Knoten' })).toBeNull();
    });
  });

  it.each([
    ['note-1', '/notes/note-1'],
    ['appointment-1', '/calendar/appointment-1'],
    ['project-1', '/projects/project-1'],
  ])('that the node %s should result into a link to its details', async (id, path) => {
    // given
    await renderPage();

    // when
    fakeCytoscape.tapNode(id);

    // then
    const info = await screen.findByRole('region', { name: 'Ausgewählter Knoten' });
    expect(within(info).getByRole('link', { name: 'Details öffnen' })).toHaveAttribute('href', path);
  });

  it('that a contract node should result into no link as long as contracts have no page', async () => {
    // given
    await renderPage();

    // when
    fakeCytoscape.tapNode('contract-1');

    // then
    const info = await screen.findByRole('region', { name: 'Ausgewählter Knoten' });
    expect(within(info).getByText(/Verträge · ACTIVE/)).toBeInTheDocument();
    expect(within(info).queryByRole('link', { name: 'Details öffnen' })).toBeNull();
  });

  it('that a tag node should result into a filter button without link and filtering by it', async () => {
    // given
    const { andyGraph } = await renderPage();

    // when
    fakeCytoscape.tapNode('tag-1');
    const info = await screen.findByRole('region', { name: 'Ausgewählter Knoten' });

    // then
    expect(within(info).queryByRole('link')).toBeNull();

    // when
    await userEvent.click(within(info).getByRole('button', { name: 'Nach diesem filtern' }));

    // then
    await waitFor(() => {
      expect(andyGraph.GET).toHaveBeenLastCalledWith('/graph', {
        params: { query: expect.objectContaining({ tag: 'home' }) as unknown },
      });
    });
  });

  it('that a node that is not current and has no status should say so', async () => {
    // given
    const graph: GraphDto = {
      ...GRAPH,
      nodes: [{ id: 'day-1', kind: 'DAY', label: '2026-12-01', active: false, date: '2026-12-01' }],
      edges: [],
    };
    const fakes = fakeRootStore(undefined, { graph });
    await renderApp('/graph', { rootStore: fakes.rootStore });
    await screen.findByText('1 Knoten, 0 Kanten');

    // when
    fakeCytoscape.tapNode('day-1');

    // then
    expect(await screen.findByText(/Tage · nicht mehr aktuell/)).toBeInTheDocument();
  });

  it('that a truncated graph should result into a hint and a large one into a note about the layout', async () => {
    // given
    const nodes = Array.from({ length: 5001 }, (_, index) => ({
      id: `n${String(index)}`,
      kind: 'TASK' as const,
      area: 'PERSONAL' as const,
      label: `Task ${String(index)}`,
      active: true,
    }));
    const graph: GraphDto = { nodes, edges: [], truncated: true, matchingElements: 9000, shownElements: 5001 };

    // when
    const fakes = fakeRootStore(undefined, { graph });
    await renderApp('/graph', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText(/Gezeigt werden 5001 von 9000 passenden Elementen/)).toBeInTheDocument();
    expect(screen.getByText(/Über 5000 Knoten: Andy ordnet sie nur einfach an/)).toBeInTheDocument();
  });

  it('that an empty graph should result into a hint', async () => {
    // given
    const graph: GraphDto = { nodes: [], edges: [], truncated: false, matchingElements: 0, shownElements: 0 };

    // when
    const fakes = fakeRootStore(undefined, { graph });
    await renderApp('/graph', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Für diese Filter gibt es nichts zu zeigen.')).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry and refresh should reload', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyGraph.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/graph', { rootStore: fakes.rootStore });
    expect(await screen.findByText('Der Graph konnte nicht geladen werden.')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByText('7 Knoten, 3 Kanten')).toBeInTheDocument();

    // when
    fakes.andyGraph.GET.mockClear();
    await userEvent.click(screen.getByRole('button', { name: 'Aktualisieren' }));

    // then
    expect(fakes.andyGraph.GET).toHaveBeenCalledOnce();
  });

  it('that a tag that is no longer known should stay selectable', async () => {
    // given
    const fakes = fakeRootStore(undefined, { taskTags: ['urgent'] });
    await fakes.rootStore.graphStore.changeTag('gone');

    // when
    await renderApp('/graph', { rootStore: fakes.rootStore });
    await screen.findByText('7 Knoten, 3 Kanten');
    const tag = screen.getByRole('combobox', { name: 'Tag' });

    // then
    await waitFor(() => {
      expect(
        within(tag)
          .getAllByRole('option')
          .map((option) => option.textContent),
      ).toEqual(['Alle Tags', 'gone', 'urgent']);
    });
    expect(tag).toHaveValue('gone');
  });
});
