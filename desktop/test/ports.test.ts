import { createServer } from 'node:net';

import { describe, expect, it } from 'vitest';

import { freePort } from '../src/ports.ts';

describe('freePort', () => {
  it('that the port should be usable', async () => {
    // when
    const port = await freePort();

    // then
    expect(port).toBeGreaterThan(0);
    await new Promise<void>((resolve, reject) => {
      const server = createServer();
      server.once('error', reject);
      server.listen(port, '127.0.0.1', () => {
        server.close(() => {
          resolve();
        });
      });
    });
  });
});

describe('freePort with a preferred port', () => {
  it('that a free preferred port should be used again', async () => {
    // given
    const first = await freePort();

    // when
    const port = await freePort(first);

    // then
    expect(port).toBe(first);
  });

  it('that a port in use should result into another port', async () => {
    // given
    const server = createServer();
    await new Promise<void>((resolve) => {
      server.listen(0, '127.0.0.1', resolve);
    });
    const taken = (server.address() as { port: number }).port;

    // when
    const port = await freePort(taken);

    // then
    expect(port).not.toBe(taken);
    expect(port).toBeGreaterThan(0);
    await new Promise<void>((resolve) => {
      server.close(() => {
        resolve();
      });
    });
  });
});
