import { expect, test, type Page } from '@playwright/test'

const nameInput = (page: Page) => page.getByLabel('Product name starts with')
const productIds = (page: Page) => page.locator('tbody tr td:first-child')

/** Matches the search request for one exact query. */
const searchFor = (query: string) => (url: URL) =>
  url.pathname === '/api/products/search' && url.searchParams.get('q') === query

test('changing a filter goes back to the first page', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText('Page 2 of 2,251')).toBeVisible()

  await page.getByLabel('Category').selectOption('TOOLS')
  await expect(page.getByText('Page 1 of 751')).toBeVisible()

  await page.getByRole('button', { name: 'Next' }).click()
  await expect(page.getByText('Page 2 of 751')).toBeVisible()

  await nameInput(page).fill('alpha')
  await expect(page.getByText('Page 1 of 1')).toBeVisible()
  await expect(productIds(page)).toHaveText(['FIX-001', 'FIX-002', 'FIX-003'])
})

test('a late reply is ignored, and Retry works after an error', async ({ page }) => {
  await page.goto('/')

  // Hold the reply to "item" until the newer search for "alpha" has finished.
  const { promise: newerSearchDone, resolve: releaseOlderReply } = Promise.withResolvers<void>()
  let olderReplySent = false
  await page.route(searchFor('item'), async (route) => {
    await newerSearchDone
    await route.continue()
    olderReplySent = true
  })
  const olderRequest = page.waitForRequest((request) => searchFor('item')(new URL(request.url())))
  await nameInput(page).fill('item')
  await olderRequest
  await nameInput(page).fill('alpha')
  await expect(page.getByRole('status')).toHaveText('4 products found')

  releaseOlderReply()
  await expect.poll(() => olderReplySent).toBe(true)
  await expect(productIds(page)).toHaveText(['FIX-001', 'FIX-002', 'FIX-003', 'FIX-007'])

  // Fail once with a 503. The retry reaches the real API.
  await page.route(
    searchFor('A+B'),
    (route) => route.fulfill({ status: 503, json: { detail: 'Search is temporarily unavailable' } }),
    { times: 1 },
  )
  await nameInput(page).fill('A+B')
  await expect(page.getByRole('alert')).toContainText('Search is temporarily unavailable')

  await page.getByRole('button', { name: 'Retry' }).click()
  await expect(productIds(page)).toHaveText(['FIX-005'])
  await expect(page.getByRole('alert')).toBeHidden()
})
