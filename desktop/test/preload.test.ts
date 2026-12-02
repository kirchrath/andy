import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';

import { describe, expect, it, vi } from 'vitest';

const SCRIPT = new URL('../src/preload.cjs', import.meta.url);

describe('preload script', () => {
  it('that the page should get a bridge that hands secrets to the shell', async () => {
    // given
    const exposeInMainWorld = vi.fn();
    const invoke = vi.fn(() => Promise.resolve());
    const required: string[] = [];
    // The script is evaluated like Electron does for a sandboxed preload: CommonJS, with a `require` that only knows electron.
    const fakeRequire = (name: string) => {
      required.push(name);
      return { contextBridge: { exposeInMainWorld }, ipcRenderer: { invoke } };
    };

    // when
    runInNewContext(readFileSync(SCRIPT, 'utf8'), { require: fakeRequire });

    // then
    expect(required).toEqual(['electron']);
    const [name, bridge] = exposeInMainWorld.mock.calls[0] as [
      string,
      { saveSecret: (...args: string[]) => Promise<void> },
    ];
    expect(name).toBe('andyShell');
    await bridge.saveSecret('core', 'ai.WORK', 'sk-1');
    expect(invoke).toHaveBeenCalledWith('andy:saveSecret', 'core', 'ai.WORK', 'sk-1');
  });

  it('that the script should be a CommonJS file without ES module syntax', () => {
    // when
    const source = readFileSync(SCRIPT, 'utf8');

    // then: a sandboxed preload cannot load ES modules, it would not run at all
    expect(source).not.toMatch(/^\s*(import|export)\s/m);
  });
});
