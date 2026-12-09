import { randomBytes } from 'node:crypto';
import { mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

import { defineConfig, devices } from '@playwright/test';

// The local edition: one program (andy-local with the service andy) with embedded PostgreSQL, started here without Docker. It needs the services
// built (./mvnw -pl andy-local -am package -DskipTests) and the user interface built for it
// (cd frontend && npm run build -- --mode localedition).
const PORT = 7090;
const TOKEN = 'e2e-local-token';
const root = join(import.meta.dirname, '..');
const executablePath = process.env['E2E_CHROMIUM_EXECUTABLE'];
const java = process.env['JAVA_HOME'] === undefined ? 'java' : join(process.env['JAVA_HOME'], 'bin', 'java');

export const LOCAL_URL = `http://127.0.0.1:${String(PORT)}`;
export const LOCAL_TOKEN = TOKEN;

export default defineConfig({
  testDir: './tests-local',
  timeout: 60_000,
  expect: { timeout: 15_000 },
  reporter: [['list']],
  workers: 1,
  use: {
    baseURL: LOCAL_URL,
    trace: 'off',
    ...(executablePath === undefined ? {} : { launchOptions: { executablePath } }),
  },
  webServer: {
    command: [
      java,
      '-jar',
      join(root, 'andy-local/target/andy-local-0.0.1-SNAPSHOT.jar'),
      `--data=${mkdtempSync(join(tmpdir(), 'andy-local-e2e-'))}`,
      `--services=${join(root, 'andy-local/target/services')}`,
      `--frontend=${join(root, 'frontend/dist')}`,
      `--token=${TOKEN}`,
      `--port=${String(PORT)}`,
    ]
      .map((part) => `"${part}"`)
      .join(' '),
    url: LOCAL_URL,
    // The master key that the desktop shell keeps in the key chain; a new one for every run, with a new data directory.
    env: { ANDY_MASTER_KEY: randomBytes(32).toString('base64') },
    timeout: 240_000,
    reuseExistingServer: false,
  },
  projects: [{ name: 'desktop', use: { ...devices['Desktop Chrome'] } }],
});
