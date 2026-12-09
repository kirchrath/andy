import { defineConfig, devices } from '@playwright/test';

import { BASE_URL } from './environment/settings.ts';

// Only needed where the browser of this Playwright version cannot be installed (e.g. restricted networks).
const executablePath = process.env['E2E_CHROMIUM_EXECUTABLE'];

export default defineConfig({
  testDir: './tests',
  globalSetup: './environment/global-setup.ts',
  globalTeardown: './environment/global-teardown.ts',
  timeout: 60_000,
  expect: { timeout: 15_000 },
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: BASE_URL,
    trace: 'off',
    ...(executablePath === undefined ? {} : { launchOptions: { executablePath } }),
  },
  projects: [
    // Configures the AI of the test tenant once (the stub), as the owner would on the settings page.
    { name: 'setup', testMatch: 'setup.spec.ts', use: { ...devices['Desktop Chrome'] } },
    { name: 'desktop', testIgnore: 'setup.spec.ts', dependencies: ['setup'], use: { ...devices['Desktop Chrome'] } },
    { name: 'mobile', testIgnore: 'setup.spec.ts', dependencies: ['setup'], use: { ...devices['Pixel 7'] } },
  ],
});
