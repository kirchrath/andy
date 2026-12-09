import type { ChildProcess, SpawnOptions } from 'node:child_process';

import type { Command } from './command.ts';

export type Spawn = (command: string, args: string[], options: SpawnOptions) => ChildProcess;

const STOP_TIMEOUT_MILLISECONDS = 30_000;

/** Starts andy-local, tells when it ends and stops it (SIGTERM, so that PostgreSQL is shut down cleanly) when the application ends. */
export class Supervisor {
  private child: ChildProcess | undefined;
  private readonly spawn: Spawn;
  private readonly onExit: (code: number | null) => void;
  private readonly stopTimeout: number;

  constructor(spawn: Spawn, onExit: (code: number | null) => void, stopTimeout = STOP_TIMEOUT_MILLISECONDS) {
    this.spawn = spawn;
    this.onExit = onExit;
    this.stopTimeout = stopTimeout;
  }

  start({ command, args, env }: Command): void {
    const child = this.spawn(command, args, { stdio: 'inherit', env: { ...process.env, ...env } });
    child.once('exit', (code) => {
      if (this.child === child) {
        this.child = undefined;
        this.onExit(code);
      }
    });
    this.child = child;
  }

  /** Stops the process and waits for it, with a hard kill when it takes too long. */
  async stop(): Promise<void> {
    const child = this.child;
    if (child === undefined) {
      return;
    }
    this.child = undefined;
    await new Promise<void>((resolve) => {
      const timer = setTimeout(() => {
        child.kill('SIGKILL');
      }, this.stopTimeout);
      child.once('exit', () => {
        clearTimeout(timer);
        resolve();
      });
      child.kill('SIGTERM');
    });
  }
}
