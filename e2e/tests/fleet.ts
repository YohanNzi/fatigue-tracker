import { expect, type Page } from '@playwright/test';

export async function openFleet(page: Page) {
  const [response] = await Promise.all([
    page.waitForResponse((response) =>
      response.request().method() === 'GET' && new URL(response.url()).pathname === '/api/aircraft'),
    page.goto('/')
  ]);
  expect(response.status(), `GET /api/aircraft returned HTTP ${response.status()}`).toBe(200);
  return response;
}
