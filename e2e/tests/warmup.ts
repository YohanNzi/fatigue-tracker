import { setTimeout as delay } from 'node:timers/promises';

// Render peut démarrer à froid. Attendre la JVM avant de contrôler les API et les bases.
export default async function globalSetup(): Promise<void> {
  const base = process.env.BASE_URL ?? 'https://fatigue-tracker.onrender.com';
  const endpoint = new URL('/actuator/health/liveness', base);
  const started = Date.now();
  const deadline = started + 240_000;
  let lastResult = 'no response';

  while (Date.now() < deadline) {
    try {
      const response = await fetch(endpoint, { signal: AbortSignal.timeout(Math.min(60_000, deadline - Date.now())) });
      lastResult = `HTTP ${response.status}`;
      if (response.ok && (await response.json()).status === 'UP') {
        console.log(`[warmup] ${endpoint.pathname} UP after ${((Date.now() - started) / 1000).toFixed(1)} s`);
        return;
      }
      if (response.ok) lastResult += ' without status UP';
    } catch (error) {
      lastResult = String(error);
    }
    await delay(Math.max(0, Math.min(3_000, deadline - Date.now())));
  }
  throw new Error(`[warmup] GET ${endpoint.pathname} never reported UP within 240 s (last result: ${lastResult})`);
}
