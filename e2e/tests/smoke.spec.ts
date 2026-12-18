import { expect, test } from '@playwright/test';
import { openFleet } from './fleet';

// Parcours public : flotte -> alertes -> un appareil. Les ids changent à chaque remise à zéro
// de la démo : on ne les code pas en dur, on lit ce que l'UI affiche.
test('parcours public : flotte, alertes, détail appareil et relevés bruts', async ({ page }) => {
  if (process.env.SIMULATE_OUTAGE === 'true') {
    await page.route('**/api/aircraft', (route) => route.fulfill({ status: 500 }));
  }

  const fleetResponse = await openFleet(page);
  const aircraft: Array<{ id: number; registration: string }> = await fleetResponse.json();
  await expect(page).toHaveURL(/\/fleet$/);

  // Flotte : titre, KPI, tableau avec des appareils.
  await expect(page.getByRole('heading', { name: 'État de fatigue de la flotte' })).toBeVisible({ timeout: 30_000 });
  const table = page.getByRole('table', { name: 'Flotte et état de fatigue par appareil' });
  await expect(table).toBeVisible();
  const rows = table.locator('tr.fleet__row');
  await expect(rows.first()).toBeVisible();
  await expect(page.getByText('Appareils suivis')).toBeVisible();

  // Alertes : au moins une ligne en maintenance et le compteur correspondant.
  await expect(page.locator('.chip--alert').first()).toBeVisible();
  await expect(table.locator('tr.fleet__row--alert').first()).toBeVisible();

  // Un appareil : clic sur l'immatriculation -> détail embarqué avec relevés.
  const first = rows.first().getByRole('button', { name: /^Voir le détail de / });
  const registration = (await first.textContent())?.trim() ?? '';
  expect(registration).toMatch(/^F-[A-Z]{4}$/);
  await first.click();
  await expect(page.getByRole('heading', { name: new RegExp(`Détail appareil.*${registration}`) })).toBeVisible();
  const readings = page.getByRole('table', { name: "Relevés de vol de l'appareil" });
  await expect(readings).toBeVisible();
  await expect(readings.locator('tr.mat-mdc-row').first()).toBeVisible();
  await expect(page.locator('[role="alert"]')).toHaveCount(0);

  const selected = aircraft.find((item) => item.registration === registration);
  if (!selected) throw new Error(`Missing ${registration} in GET /api/aircraft`);
  const rawPath = `/api/aircraft/${selected.id}/raw-readings`;

  // The demo reset loads MongoDB after the relational fleet is available.
  await expect.poll(async () => {
    const rawReadings = await page.request.get(rawPath, { params: { size: 1 }, timeout: 5_000 });
    expect(rawReadings.status(), `GET ${rawPath} returned HTTP ${rawReadings.status()}`).toBe(200);
    const payload: { content?: unknown } | null = await rawReadings.json();
    const content = payload?.content;
    if (!Array.isArray(content)) throw new Error(`GET ${rawPath} returned an invalid MongoDB readings page`);
    return content.length;
  }, {
    message: `GET ${rawPath} returned no MongoDB readings`,
    intervals: [1_000, 2_000, 3_000],
    timeout: 12_000
  }).toBeGreaterThan(0);
});
