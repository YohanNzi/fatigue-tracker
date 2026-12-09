// Réveille le service Render (offre gratuite) avant les tests et journalise le temps de réveil.
export default async function globalSetup(): Promise<void> {
  const base = process.env.BASE_URL ?? 'https://fatigue-tracker.onrender.com';
  const t0 = Date.now();
  const deadline = t0 + 240_000;
  let status = 0;
  while (Date.now() < deadline) {
    try {
      const r = await fetch(`${base}/api/aircraft`, { signal: AbortSignal.timeout(60_000) });
      status = r.status;
      if (r.ok) break;
    } catch {
      /* service encore en train de démarrer */
    }
    await new Promise((res) => setTimeout(res, 3_000));
  }
  console.log(`[warmup] ${base}/api/aircraft -> ${status} en ${((Date.now() - t0) / 1000).toFixed(1)} s`);
  if (status !== 200) throw new Error(`Démo indisponible après réveil (dernier statut ${status})`);
}
