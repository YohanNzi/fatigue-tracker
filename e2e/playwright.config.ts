import { defineConfig } from '@playwright/test';

// Démo Render gratuite : réveil à froid de 30 s à ~2-3 min observé. Le premier appel est donc
// fait dans un globalSetup avec un budget large ; les tests eux-mêmes restent à budget normal.
const BASE_URL = process.env.BASE_URL ?? 'https://fatigue-tracker.onrender.com';

export default defineConfig({
  testDir: './tests',
  globalSetup: './tests/warmup.ts',
  retries: 0,
  workers: 1,
  reporter: [['list']],
  outputDir: 'test-results',
  use: {
    baseURL: BASE_URL,
    trace: 'retain-on-failure',
    actionTimeout: 15_000
  },
  projects: [
    // Parcours public réel : doit être vert.
    { name: 'smoke', testMatch: /smoke\.spec\.ts/, timeout: 60_000 },
    // Vérifie que le contrôle de flotte échoue pour la 500 simulée et conserve la trace.
    { name: 'negatif', testMatch: /negatif\.spec\.ts/, timeout: 30_000, use: { trace: 'on' } }
  ]
});
