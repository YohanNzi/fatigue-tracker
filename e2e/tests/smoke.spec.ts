import { expect, test } from '@playwright/test';

// Parcours public : flotte -> alertes -> un appareil. Les ids changent à chaque remise à zéro
// de la démo : on ne les code pas en dur, on lit ce que l'UI affiche.
test('parcours public : flotte, alertes, détail appareil', async ({ page }) => {
  await page.goto('/');
  await expect(page).toHaveURL(/\/fleet$/);

  // Flotte : titre, KPI, tableau avec des appareils.
  await expect(page.getByRole('heading', { name: 'État de fatigue de la flotte' })).toBeVisible({ timeout: 30_000 });
  const table = page.getByRole('table', { name: 'Flotte et état de fatigue par appareil' });
  await expect(table).toBeVisible();
  const rows = table.locator('tr.fleet__row');
  expect(await rows.count()).toBeGreaterThan(0);
  await expect(page.getByText('Appareils suivis')).toBeVisible();

  // Alertes : au moins une ligne en maintenance et le compteur correspondant.
  await expect(page.locator('.chip--alert').first()).toBeVisible();
  expect(await table.locator('tr.fleet__row--alert').count()).toBeGreaterThan(0);

  // Un appareil : clic sur l'immatriculation -> détail embarqué avec relevés.
  const first = rows.first().getByRole('button', { name: /^Voir le détail de / });
  const registration = (await first.textContent())?.trim() ?? '';
  expect(registration).toMatch(/^F-[A-Z]{4}$/);
  await first.click();
  await expect(page.getByRole('heading', { name: new RegExp(`Détail appareil.*${registration}`) })).toBeVisible();
  const readings = page.getByRole('table', { name: "Relevés de vol de l'appareil" });
  await expect(readings).toBeVisible();
  expect(await readings.locator('tr.mat-mdc-row').count()).toBeGreaterThan(0);
  await expect(page.locator('[role="alert"]')).toHaveCount(0);
});
