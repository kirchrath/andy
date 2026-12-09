import { EventEmitter } from 'node:events';
import type { ChildProcess } from 'node:child_process';

import { describe, expect, it, vi } from 'vitest';

import { Supervisor } from '../src/supervisor.ts';

function fakeChild() {
  const child = new EventEmitter() as EventEmitter & { kill: ReturnType<typeof vi.fn> };
  child.kill = vi.fn();
  return child;
}

describe('Supervisor', () => {
  it('that the process should be started with the command', () => {
    // given
    const child = fakeChild();
    const spawn = vi.fn(() => child as unknown as ChildProcess);

    // when
    new Supervisor(spawn, vi.fn()).start({ command: 'java', args: ['-jar', 'a.jar'], env: { ANDY_MASTER_KEY: 'k' } });

    // then
    expect(spawn).toHaveBeenCalledWith('java', ['-jar', 'a.jar'], {
      stdio: 'inherit',
      env: { ...process.env, ANDY_MASTER_KEY: 'k' },
    });
  });

  it('that an unexpected end should be reported once', () => {
    // given
    const child = fakeChild();
    const onExit = vi.fn();
    new Supervisor(() => child as unknown as ChildProcess, onExit).start({ command: 'java', args: [] });

    // when
    child.emit('exit', 3);

    // then
    expect(onExit).toHaveBeenCalledExactlyOnceWith(3);
  });

  it('that stopping should end the process with SIGTERM and not report it', async () => {
    // given
    const child = fakeChild();
    child.kill.mockImplementation(() => child.emit('exit', 0));
    const onExit = vi.fn();
    const supervisor = new Supervisor(() => child as unknown as ChildProcess, onExit);
    supervisor.start({ command: 'java', args: [] });

    // when
    await supervisor.stop();
    await supervisor.stop();

    // then
    expect(child.kill).toHaveBeenCalledExactlyOnceWith('SIGTERM');
    expect(onExit).not.toHaveBeenCalled();
  });

  it('that a process that does not end should be killed after the timeout', async () => {
    // given
    vi.useFakeTimers();
    const child = fakeChild();
    child.kill.mockImplementation((signal: string) => {
      if (signal === 'SIGKILL') {
        child.emit('exit', null);
      }
    });
    const supervisor = new Supervisor(() => child as unknown as ChildProcess, vi.fn(), 1000);
    supervisor.start({ command: 'java', args: [] });

    // when
    const stopping = supervisor.stop();
    await vi.advanceTimersByTimeAsync(1000);
    await stopping;

    // then
    expect(child.kill).toHaveBeenNthCalledWith(1, 'SIGTERM');
    expect(child.kill).toHaveBeenNthCalledWith(2, 'SIGKILL');
    vi.useRealTimers();
  });

  it('that stopping without a started process should do nothing', async () => {
    // when / then
    await new Supervisor(vi.fn(), vi.fn()).stop();
  });
});
