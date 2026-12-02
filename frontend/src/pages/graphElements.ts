import type { ElementDefinition, LayoutOptions } from 'cytoscape';

import type { GraphDto, NodeKindDto } from '../api';

/** Up to this many nodes the layout is a force simulation; beyond it, it would take far too long in a browser. */
export const FORCE_LAYOUT_MAX = 5000;

export const KIND_COLORS: Record<NodeKindDto, string> = {
  TASK: '#3b5bdb',
  NOTE: '#f08c00',
  APPOINTMENT: '#2f9e44',
  ALERT: '#e03131',
  INVOICE: '#c2255c',
  CONTRACT: '#0b7285',
  SHOPPING_ITEM: '#5c940d',
  PROJECT: '#7048e8',
  TAG: '#868e96',
  DAY: '#0c8599',
};

/** Elements are drawn as circles, projects as rounded squares, the hubs (tags and days) as diamonds and tags. */
export const KIND_SHAPES: Record<NodeKindDto, string> = {
  TASK: 'ellipse',
  NOTE: 'ellipse',
  APPOINTMENT: 'ellipse',
  ALERT: 'ellipse',
  INVOICE: 'ellipse',
  CONTRACT: 'ellipse',
  SHOPPING_ITEM: 'ellipse',
  PROJECT: 'round-rectangle',
  TAG: 'diamond',
  DAY: 'tag',
};

export function toElements(graph: GraphDto): ElementDefinition[] {
  const nodes = graph.nodes.map((node) => ({
    group: 'nodes' as const,
    data: { id: node.id, label: node.label, kind: node.kind, active: node.active },
  }));
  const edges = graph.edges.map((edge) => ({
    group: 'edges' as const,
    data: { id: `${edge.source}>${edge.target}`, source: edge.source, target: edge.target, kind: edge.kind },
  }));
  return [...nodes, ...edges];
}

export function layoutFor(nodeCount: number): LayoutOptions {
  return nodeCount <= FORCE_LAYOUT_MAX
    ? { name: 'cose', animate: false, fit: true, nodeDimensionsIncludeLabels: false }
    : { name: 'grid', fit: true, avoidOverlap: false };
}
