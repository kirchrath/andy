import { render } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { fakeCytoscape, GRAPH } from '../test';
import { GraphCanvas } from './GraphCanvas';

describe('GraphCanvas', () => {
  it('that a graph should result into its elements and a layout, and unmounting into a destroyed graph', () => {
    // given
    fakeCytoscape.factory.mockClear();

    // when
    const { unmount } = render(<GraphCanvas graph={GRAPH} selectedId={null} onSelect={vi.fn()} label="Graph" />);

    // then
    expect(fakeCytoscape.factory).toHaveBeenCalledOnce();
    expect(fakeCytoscape.remove).toHaveBeenCalled();
    expect(fakeCytoscape.add).toHaveBeenCalledWith(
      expect.arrayContaining([expect.objectContaining({ group: 'nodes' })]),
    );
    expect(fakeCytoscape.core.layout).toHaveBeenCalledWith(expect.objectContaining({ name: 'cose' }));
    expect(fakeCytoscape.run).toHaveBeenCalled();

    // when
    unmount();

    // then
    expect(fakeCytoscape.destroy).toHaveBeenCalledOnce();
  });

  it('that a tap on a node should result into selecting it and a tap on the background into clearing it', () => {
    // given
    const onSelect = vi.fn();
    render(<GraphCanvas graph={GRAPH} selectedId={null} onSelect={onSelect} label="Graph" />);

    // when
    fakeCytoscape.tapNode('task-1');
    fakeCytoscape.tapBackground();

    // then
    expect(onSelect).toHaveBeenNthCalledWith(1, 'task-1');
    expect(onSelect).toHaveBeenNthCalledWith(2, null);
  });

  it('that a selected node should result into its selection in the graph', () => {
    // given
    fakeCytoscape.select.mockClear();
    const { rerender } = render(<GraphCanvas graph={GRAPH} selectedId={null} onSelect={vi.fn()} label="Graph" />);
    expect(fakeCytoscape.select).not.toHaveBeenCalled();

    // when
    rerender(<GraphCanvas graph={GRAPH} selectedId="note-1" onSelect={vi.fn()} label="Graph" />);

    // then
    expect(fakeCytoscape.getElementById).toHaveBeenCalledWith('note-1');
    expect(fakeCytoscape.select).toHaveBeenCalledOnce();
    expect(fakeCytoscape.unselect).toHaveBeenCalled();
  });
});
