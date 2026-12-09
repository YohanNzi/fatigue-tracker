import { expect, test } from '@playwright/test';

// Cas négatif attendu : si l'API répond 500, le contrôle de fumée DOIT échouer.
// test.fail() fait passer ce test tant que le parcours échoue ; il devient rouge si le contrôle
// cesse de détecter la panne. Limite : test.fail() accepte n'importe quel échec ; c'est le projet
// smoke, vert sur la vraie démo, qui garantit que les sélecteurs sont bons. La trace est toujours
// enregistrée pour ce projet (trace: 'on', car Playwright ne garde pas celle d'un échec attendu) :
// npx playwright show-trace test-results/<dossier>/trace.zip
test('une 500 simulée sur /api/aircraft fait échouer le parcours public', async ({ page }) => {
  test.fail();
  await page.route('**/api/aircraft', (route) =>
    route.fulfill({ status: 500, contentType: 'application/json', body: '{"error":"simulated"}' })
  );

  await page.goto('/');
  const table = page.getByRole('table', { name: 'Flotte et état de fatigue par appareil' });
  await expect(table).toBeVisible();
  expect(await table.locator('tr.fleet__row').count()).toBeGreaterThan(0);
});
