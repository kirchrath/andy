import { createServer, type AddressInfo } from 'node:net';

const LOOPBACK = '127.0.0.1';

async function listenOn(port: number): Promise<number | undefined> {
  const server = createServer();
  const listening = await new Promise<boolean>((resolve) => {
    server.once('error', () => {
      resolve(false);
    });
    server.listen(port, LOOPBACK, () => {
      resolve(true);
    });
  });
  if (!listening) {
    return undefined;
  }
  const { port: used } = server.address() as AddressInfo;
  await new Promise<void>((resolve) => {
    server.close(() => {
      resolve();
    });
  });
  return used;
}

/**
 * A port of the own computer that nobody uses at the moment. The preferred one (the one of the last start) is taken if it
 * is free: the page is stored per address, so its settings (e.g. the notifications) are only kept with the same port.
 */
export async function freePort(preferred?: number): Promise<number> {
  const wanted = preferred === undefined ? undefined : await listenOn(preferred);
  return wanted ?? ((await listenOn(0)) as number);
}
