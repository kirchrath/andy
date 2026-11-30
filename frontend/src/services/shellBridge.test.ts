import { describe, expect, it, vi } from 'vitest';

import { shellBridge } from './shellBridge';

describe('shellBridge', () => {
  it('that a page inside the shell should result into its bridge and a browser into none', () => {
    // given
    const bridge = { saveSecret: vi.fn(() => Promise.resolve()) };

    // when / then
    expect(shellBridge({ andyShell: bridge })).toBe(bridge);
    expect(shellBridge({})).toBeUndefined();
    expect(shellBridge()).toBeUndefined();
  });
});
