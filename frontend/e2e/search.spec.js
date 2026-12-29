import { expect, test } from '@playwright/test';

test.describe('SearchHub browser journeys', () => {
  test('searches by prefix and category, excludes hidden fixtures, and formats USD', async ({ page }) => {
    await page.route('**/api/products/search*', async (route) => {
      const url = new URL(route.request().url());
      const q = (url.searchParams.get('q') || '').trim().toLowerCase();
      const category = url.searchParams.get('category') || '';

      if (q === 'alpha' && category === 'TOOLS') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            items: [
              { id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 },
              { id: 'FIX-002', name: 'Alpha Drill', category: 'TOOLS', priceCents: 12000 },
              { id: 'FIX-003', name: 'Alpha Driver', category: 'TOOLS', priceCents: 15000 },
            ],
            page: 0,
            size: 20,
            total: 3,
            totalPages: 1,
          }),
        });
        return;
      }

      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [
            { id: 'FIX-005', name: 'A+B Adapter', category: 'ELECTRONICS', priceCents: 2500 },
          ],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      });
    });

    await page.goto('/');
    await expect(page.getByText('A+B Adapter')).toBeVisible();

    await page.getByLabel('Product Name Prefix').fill('alpha');
    await page.getByLabel('Category').selectOption('TOOLS');

    await expect(page.getByText('3 matching products')).toBeVisible();
    await expect(page.getByText('FIX-001')).toBeVisible();
    await expect(page.getByText('$100.00')).toBeVisible();
    await expect(page.getByText('FIX-004')).toHaveCount(0);
  });

  test('ignores delayed older response so latest query wins', async ({ page }) => {
    await page.route('**/api/products/search*', async (route) => {
      const url = new URL(route.request().url());
      const q = url.searchParams.get('q') || '';

      if (q === 'slow') {
        await new Promise((r) => setTimeout(r, 450));
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            items: [{ id: 'STALE-1', name: 'Stale Slow Item', category: 'TOOLS', priceCents: 999 }],
            page: 0,
            size: 20,
            total: 1,
            totalPages: 1,
          }),
        });
        return;
      }

      if (q === 'fast') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            items: [{ id: 'FIX-005', name: 'A+B Adapter', category: 'ELECTRONICS', priceCents: 2500 }],
            page: 0,
            size: 20,
            total: 1,
            totalPages: 1,
          }),
        });
        return;
      }

      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [{ id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      });
    });

    await page.goto('/');
    await expect(page.getByText('Alpha Drill')).toBeVisible();

    const input = page.getByLabel('Product Name Prefix');
    await input.fill('slow');
    await page.waitForTimeout(350);
    await input.fill('fast');

    await expect(page.getByText('A+B Adapter')).toBeVisible();
    await page.waitForTimeout(550);
    await expect(page.getByText('A+B Adapter')).toBeVisible();
    await expect(page.getByText('Stale Slow Item')).toHaveCount(0);
  });

  test('enforces page 1000 cap, empty state, and clears stale rows on error', async ({ page }) => {
    await page.route('**/api/products/search*', async (route) => {
      const url = new URL(route.request().url());
      const q = url.searchParams.get('q') || '';
      const category = url.searchParams.get('category') || '';

      if (category === 'OFFICE') {
        await route.fulfill({
          status: 400,
          contentType: 'application/json',
          body: JSON.stringify({ status: 400, error: 'Bad Request', message: 'Simulated API error' }),
        });
        return;
      }

      if (q === 'none') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], page: 0, size: 20, total: 0, totalPages: 0 }),
        });
        return;
      }

      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [{ id: 'ITEM-20001', name: 'Item 20001', category: 'TOOLS', priceCents: 500 }],
          page: 1000,
          size: 20,
          total: 45006,
          totalPages: 2251,
        }),
      });
    });

    await page.goto('/');
    await expect(page.getByText('Item 20001')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Next' })).toBeDisabled();
    await expect(page.getByText(/Page 1001 of 2251/)).toBeVisible();

    await page.getByLabel('Product Name Prefix').fill('none');
    await expect(page.getByText('No active products match your search.')).toBeVisible();

    await page.getByLabel('Category').selectOption('OFFICE');
    await expect(page.getByRole('alert')).toHaveText('Simulated API error');
    await expect(page.getByText('Item 20001')).toHaveCount(0);
  });
});
