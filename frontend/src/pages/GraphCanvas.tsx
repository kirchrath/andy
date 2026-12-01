import cytoscape, { type Core, type NodeSingular, type StylesheetJson } from 'cytoscape';
import { useEffect, useRef, useState } from 'react';

import type { GraphDto, NodeKindDto } from '../api';
import { KIND_COLORS, KIND_SHAPES, layoutFor, toElements } from './graphElements';

const KINDS = Object.keys(KIND_COLORS) as NodeKindDto[];
const SELECTED_COLOR = '#f59f00';
const HOVER_CLASS = 'hover';

const NODE_SIZE = 14;
const FONT_SIZE = 10;
const LABEL_MARGIN = 3;
const SELECTED_BORDER = 3;
const EDGE_WIDTH = 1;

/**
 * The style for a zoom level. Cytoscape draws everything bigger when zooming in; the sizes are divided by the zoom, so that nodes,
 * labels and edges keep the size on the screen and only the distances between them change.
 */
function styleFor(zoom: number): StylesheetJson {
  return [
    {
      selector: 'node',
      style: {
        label: '',
        'font-size': FONT_SIZE / zoom,
        'text-valign': 'bottom',
        'text-margin-y': LABEL_MARGIN / zoom,
        width: NODE_SIZE / zoom,
        height: NODE_SIZE / zoom,
      },
    },
    ...KINDS.map((kind) => ({
      selector: `node[kind = "${kind}"]`,
      style: { 'background-color': KIND_COLORS[kind], shape: KIND_SHAPES[kind] as never },
    })),
    // The label of a node is shown only while the mouse is over it, so that many nodes do not cover each other with text.
    {
      selector: `node.${HOVER_CLASS}`,
      style: {
        label: 'data(label)',
        'z-index': 10,
        'text-background-color': '#ffffff',
        'text-background-opacity': 0.9,
        'text-background-padding': `${String(3 / zoom)}px`,
        'text-background-shape': 'roundrectangle',
      },
    },
    { selector: 'node[?active = false]', style: { opacity: 0.45 } },
    { selector: 'node:selected', style: { 'border-width': SELECTED_BORDER / zoom, 'border-color': SELECTED_COLOR } },
    { selector: 'edge', style: { width: EDGE_WIDTH / zoom, 'line-color': '#ced4da', 'curve-style': 'haystack' } },
  ];
}

interface GraphCanvasProps {
  graph: GraphDto;
  selectedId: string | null;
  onSelect: (id: string | null) => void;
  label: string;
}

/** Draws the graph with Cytoscape.js; a tap on a node selects it, a tap on the background clears the selection. */
export function GraphCanvas({ graph, selectedId, onSelect, label }: GraphCanvasProps) {
  const container = useRef<HTMLDivElement>(null);
  const [core, setCore] = useState<Core | null>(null);
  const select = useRef(onSelect);

  useEffect(() => {
    select.current = onSelect;
  });

  useEffect(() => {
    const created = cytoscape({ container: container.current, style: styleFor(1), minZoom: 0.02, maxZoom: 4 });
    created.on('tap', (event) => {
      const target = event.target as Core | NodeSingular;
      select.current(target === created ? null : (target as NodeSingular).id());
    });
    created.on('mouseover', 'node', (event) => {
      (event.target as NodeSingular).addClass(HOVER_CLASS);
    });
    created.on('mouseout', 'node', (event) => {
      (event.target as NodeSingular).removeClass(HOVER_CLASS);
    });
    // Once per frame at most, however many zoom events a wheel turn or a pinch makes.
    let frame = 0;
    created.on('zoom', () => {
      if (frame === 0) {
        frame = requestAnimationFrame(() => {
          frame = 0;
          created.style(styleFor(created.zoom()));
        });
      }
    });
    setCore(created);
    return () => {
      cancelAnimationFrame(frame);
      created.destroy();
    };
  }, []);

  useEffect(() => {
    if (core === null) {
      return;
    }
    core.batch(() => {
      core.elements().remove();
      core.add(toElements(graph));
    });
    core.layout(layoutFor(graph.nodes.length)).run();
  }, [core, graph]);

  useEffect(() => {
    if (core === null) {
      return;
    }
    core.elements().unselect();
    if (selectedId !== null) {
      core.getElementById(selectedId).select();
    }
  }, [core, selectedId, graph]);

  return <div ref={container} className="graph-canvas" role="img" aria-label={label} />;
}
