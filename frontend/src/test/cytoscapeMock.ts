import { vi } from 'vitest';

type EventHandler = (event: { target: unknown }) => void;

/**
 * A stand-in for Cytoscape.js, which needs a canvas that jsdom does not have. It records what the graph canvas asks for;
 * `tapNode` and `tapBackground` play a tap on a node or on the background, `hoverNode` and `leaveNode` the mouse over and out of a
 * node (the label of a node is shown only then).
 */
export function createFakeCytoscape() {
  const handlers = new Map<string, EventHandler[]>();
  const addClass = vi.fn();
  const removeClass = vi.fn();
  const unselect = vi.fn();
  const remove = vi.fn();
  const run = vi.fn();
  const select = vi.fn();
  const add = vi.fn();
  const destroy = vi.fn();
  let zoomLevel = 1;
  const style = vi.fn();
  const getElementById = vi.fn(() => ({ select }));
  const core = {
    on: vi.fn((event: string, ...rest: unknown[]) => {
      handlers.set(event, [...(handlers.get(event) ?? []), rest.at(-1) as EventHandler]);
    }),
    destroy,
    batch: vi.fn((action: () => void) => {
      action();
    }),
    elements: vi.fn(() => ({ remove, unselect })),
    add,
    layout: vi.fn(() => ({ run })),
    getElementById,
    zoom: vi.fn(() => zoomLevel),
    style,
  };
  const factory = vi.fn(() => core);
  return {
    factory,
    core,
    add,
    destroy,
    run,
    select,
    unselect,
    remove,
    getElementById,
    addClass,
    removeClass,
    style,
    /** Plays a zoom of the graph to the given level (the style follows with the next frame). */
    zoomTo: (level: number) => {
      zoomLevel = level;
      handlers.get('zoom')?.forEach((handler) => {
        handler({ target: core });
      });
    },
    tapNode: (id: string) => {
      handlers.get('tap')?.forEach((handler) => {
        handler({ target: { id: () => id } });
      });
    },
    tapBackground: () => {
      handlers.get('tap')?.forEach((handler) => {
        handler({ target: core });
      });
    },
    hoverNode: () => {
      handlers.get('mouseover')?.forEach((handler) => {
        handler({ target: { addClass, removeClass } });
      });
    },
    leaveNode: () => {
      handlers.get('mouseout')?.forEach((handler) => {
        handler({ target: { addClass, removeClass } });
      });
    },
  };
}

export const fakeCytoscape = createFakeCytoscape();
