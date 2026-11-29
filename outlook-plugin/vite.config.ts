import { defineConfig } from 'vitest/config';

// The content script is one file that Chrome loads into Outlook; manifest.json comes from public/.
export default defineConfig({
  build: {
    lib: { entry: 'src/content.ts', formats: ['iife'], name: 'andyOutlook', fileName: () => 'content.js' },
    emptyOutDir: true,
  },
  test: {
    environment: 'jsdom',
    globals: true,
    coverage: {
      provider: 'v8',
      include: ['src/**/*.ts'],
      exclude: ['src/content.ts', 'src/**/*.test.ts'],
      thresholds: { statements: 100, branches: 100, functions: 100, lines: 100 },
    },
  },
});
