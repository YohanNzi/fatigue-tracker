import { expect, test } from '@playwright/test';
import { openFleet } from './fleet';

test('une 500 simulée sur /api/aircraft fait échouer le parcours public', async ({ page }) => {
  await page.route('**/api/aircraft', (route) => route.fulfill({ status: 500 }));

  await expect(openFleet(page)).rejects.toThrow('GET /api/aircraft returned HTTP 500');
});
