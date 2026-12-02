import { describe, expect, it } from 'vitest';

import { GRAPH } from '../test';
import { FORCE_LAYOUT_MAX, KIND_COLORS, KIND_SHAPES, layoutFor, toElements } from './graphElements';

describe('toElements', () => {
  it('that a graph should result into node and edge elements with their kind', () => {
    // when
    const elements = toElements(GRAPH);

    // then
    expect(elements).toHaveLength(GRAPH.nodes.length + GRAPH.edges.length);
    expect(elements[0]).toEqual({
      group: 'nodes',
      data: { id: 'task-1', label: 'Pay the electricity bill', kind: 'TASK', active: true },
    });
    expect(elements.at(-1)).toEqual({
      group: 'edges',
      data: { id: 'appointment-1>day-1', source: 'appointment-1', target: 'day-1', kind: 'ON_DAY' },
    });
  });

  it('that every kind should have a color and a shape', () => {
    // then
    expect(Object.keys(KIND_COLORS)).toEqual(Object.keys(KIND_SHAPES));
    expect(Object.keys(KIND_COLORS)).toHaveLength(10);
  });
});

describe('layoutFor', () => {
  it('that a graph up to the limit should result into a force layout and a larger one into a grid', () => {
    // then
    expect(layoutFor(FORCE_LAYOUT_MAX)).toMatchObject({ name: 'cose', animate: false });
    expect(layoutFor(FORCE_LAYOUT_MAX + 1)).toMatchObject({ name: 'grid' });
  });
});
