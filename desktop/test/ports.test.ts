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
