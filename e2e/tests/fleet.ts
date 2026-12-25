import { expect, type Page, type Response } from '@playwright/test';

/** Attend l'appel et nomme tout de suite celui qui casse, sans attendre l'interface. */
async function apiResponse(page: Page, path: string): Promise<Response> {
  const response = await page.waitForResponse((candidate) =>
    candidate.request().method() === 'GET' && new URL(candidate.url()).pathname === path);
  expect(response.status(), `GET ${path} returned HTTP ${response.status()}`).toBe(200);
  return response;
}

/** Ouvre la flotte. L'écran croise deux API : l'échec de l'une annule la requête de l'autre. */
export async function openFleet(page: Page): Promise<Response> {
  const [aircraft] = await Promise.all([
    apiResponse(page, '/api/aircraft'),
    apiResponse(page, '/api/fatigue'),
    page.goto('/')
  ]);
  return aircraft;
}
