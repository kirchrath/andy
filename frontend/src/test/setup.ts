import '@testing-library/jest-dom/vitest';

import { cleanup } from '@testing-library/react';
import { configure } from 'mobx';
import { afterEach, vi } from 'vitest';

configure({ enforceActions: 'always' });

// Cytoscape.js needs a canvas that jsdom does not have.
vi.mock('cytoscape', async () => ({ default: (await import('./cytoscapeMock')).fakeCytoscape.factory }));

afterEach(() => {
  cleanup();
  window.localStorage.clear();
});
