import { vi } from 'vitest';

type TapHandler = (event: { target: unknown }) => void;

/**
 * A stand-in for Cytoscape.js, which needs a canvas that jsdom does not have. It records what the graph canvas asks for;
 * `tap` plays a tap on a node or on the background.
 */
export function createFakeCytoscape() {
  const handlers: TapHandler[] = [];
  const unselect = vi.fn();
  const remove = vi.fn();
  const run = vi.fn();
  const select = vi.fn();
  const add = vi.fn();
  const destroy = vi.fn();
  const getElementById = vi.fn(() => ({ select }));
  const core = {
    on: vi.fn((_event: string, handler: TapHandler) => {
      handlers.push(handler);
    }),
    destroy,
    batch: vi.fn((action: () => void) => {
      action();
    }),
    elements: vi.fn(() => ({ remove, unselect })),
    add,
    layout: vi.fn(() => ({ run })),
    getElementById,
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
    tapNode: (id: string) => {
      handlers.forEach((handler) => {
        handler({ target: { id: () => id } });
      });
    },
    tapBackground: () => {
      handlers.forEach((handler) => {
        handler({ target: core });
      });
    },
  };
}

export const fakeCytoscape = createFakeCytoscape();
