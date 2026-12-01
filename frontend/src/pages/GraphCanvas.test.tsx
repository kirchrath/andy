import { render } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { fakeCytoscape, GRAPH } from '../test';
import { GraphCanvas } from './GraphCanvas';

type StyleRule = { selector: string; style: Record<string, unknown> };

function rule(call: unknown, selector: string): Record<string, unknown> | undefined {
  return (call as StyleRule[]).find((entry) => entry.selector === selector)?.style;
}

describe('GraphCanvas', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('that zooming should keep the size of nodes, labels and edges on the screen', () => {
    // given
    vi.useFakeTimers({ toFake: ['requestAnimationFrame', 'cancelAnimationFrame'] });
    fakeCytoscape.style.mockClear();
    render(<GraphCanvas graph={GRAPH} selectedId={null} onSelect={vi.fn()} label="Graph" />);

    // when: several zoom events of one wheel turn
    fakeCytoscape.zoomTo(1.5);
    fakeCytoscape.zoomTo(2);
    vi.advanceTimersByTime(20);

    // then: one new style, sizes divided by the zoom
    expect(fakeCytoscape.style).toHaveBeenCalledOnce();
    const [stylesheet] = fakeCytoscape.style.mock.calls[0] as [unknown];
    expect(rule(stylesheet, 'node')).toMatchObject({ width: 7, height: 7, 'font-size': 5 });
    expect(rule(stylesheet, 'node:selected')).toMatchObject({ 'border-width': 1.5 });
    expect(rule(stylesheet, 'edge')).toMatchObject({ width: 0.5 });

    // when: the next wheel turn
    fakeCytoscape.zoomTo(0.5);
    vi.advanceTimersByTime(20);

    // then
    expect(fakeCytoscape.style).toHaveBeenCalledTimes(2);
    expect(rule((fakeCytoscape.style.mock.calls[1] as [unknown])[0], 'node')).toMatchObject({ width: 28 });
  });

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

  it('that the label of a node should be shown only while the mouse is over it', () => {
    // given
    fakeCytoscape.addClass.mockClear();
    fakeCytoscape.removeClass.mockClear();
    render(<GraphCanvas graph={GRAPH} selectedId={null} onSelect={vi.fn()} label="Graph" />);

    // when
    fakeCytoscape.hoverNode();
    fakeCytoscape.leaveNode();

    // then
    expect(fakeCytoscape.addClass).toHaveBeenCalledWith('hover');
    expect(fakeCytoscape.removeClass).toHaveBeenCalledWith('hover');
    const [{ style }] = fakeCytoscape.factory.mock.calls.at(-1) as unknown as [
      { style: { selector: string; style: Record<string, unknown> }[] },
    ];
    expect(style.find(({ selector }) => selector === 'node')?.style['label']).toBe('');
    expect(style.find(({ selector }) => selector === 'node.hover')?.style['label']).toBe('data(label)');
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
