import { chromium, expect } from '@playwright/test'
import assert from 'node:assert/strict'

const base = process.env.LIVE_URL
if (!base) throw new Error('Set LIVE_URL to a shared fictional demo you control.')
const browser = await chromium.launch(process.env.PLAYWRIGHT_CHANNEL ? { channel: process.env.PLAYWRIGHT_CHANNEL } : {})
const first = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
const second = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
const a = await first.newPage(), b = await second.newPage()
const prefix = 'Browser check ' + Date.now()
const errors = []
for (const page of [a, b]) page.on('pageerror', error => errors.push(error.message))
let headers
const created = []
try {
  const session = await first.request.post(base + '/api/demo/sessions', { data: { persona: 'alex' } })
  assert.equal(session.status(), 200)
  headers = { Authorization: 'Bearer ' + (await session.json()).token }
  await Promise.all([a.goto(base), b.goto(base)])
  for (const page of [a, b]) await expect(page.getByRole('button', { name: 'Shared workspace', exact: true })).toBeVisible()
  for (const title of [prefix + ' Orchard', prefix + ' Orchrd']) {
    await a.getByRole('button', { name: 'Add a book', exact: true }).click()
    const dialog = a.getByRole('dialog')
    await dialog.getByLabel('Book title').fill(title)
    await dialog.getByLabel('Author', { exact: false }).fill(prefix + ' Author')
    const response = a.waitForResponse(r => r.url().endsWith('/api/books') && r.request().method() === 'POST')
    await dialog.getByRole('button', { name: 'Add book', exact: true }).click()
    created.push((await (await response).json()).id)
    await expect(dialog).not.toBeVisible()
  }
  await b.getByRole('button', { name: 'Refresh workspace', exact: true }).click()
  await b.getByRole('navigation').getByRole('button', { name: 'Book catalog', exact: true }).click()
  await b.getByRole('textbox', { name: 'Search title, author, year or ISBN…' }).fill(prefix)
  await expect(b.getByRole('button', { name: prefix + ' Orchard', exact: false }).first()).toBeVisible()
  await a.getByRole('button', { name: 'Run analysis', exact: true }).click()
  await expect(a.getByText('Analysis complete. Your review queue is up to date.')).toBeVisible()
  for (const page of [a, b]) {
    await page.getByRole('button', { name: 'Refresh workspace', exact: true }).click()
    await page.getByRole('navigation').getByRole('button', { name: /Review queue/ }).click()
    await page.getByRole('textbox', { name: 'Find a book pair…' }).fill(prefix)
    await page.getByRole('button', { name: 'Review', exact: true }).click()
    const dialog = page.getByRole('dialog')
    if (page === b) await dialog.getByLabel('Review as').selectOption('mira')
    await dialog.getByRole('button', { name: 'Yes, a duplicate' }).click()
    await expect(dialog.getByText(page === a ? 'Your vote is in.' : 'This decision is final.', { exact: false })).toBeVisible()
    await dialog.getByRole('button', { name: 'Close dialog' }).click()
  }
  const links = await first.request.get(base + '/api/books/' + created[0] + '/duplicates', { headers })
  assert.equal(links.status(), 200)
  assert.ok((await links.json()).some(book => book.id === created[1]))
  await b.reload()
  await expect(b.getByRole('button', { name: 'Shared workspace', exact: true })).toBeVisible()
  await b.getByRole('button', { name: 'Confirmed', exact: true }).click()
  await b.getByRole('textbox', { name: 'Find a book pair…' }).fill(prefix)
  await expect(b.getByRole('button', { name: 'View', exact: true })).toBeVisible()
  await b.getByRole('navigation').getByRole('button', { name: 'Book catalog', exact: true }).click()
  await b.getByRole('textbox', { name: 'Search title, author, year or ISBN…' }).fill(prefix + ' Orchard')
  await b.getByRole('button', { name: prefix + ' Orchard', exact: false }).first().click()
  await b.getByRole('dialog').getByRole('button', { name: 'Edit record' }).click()
  await b.getByRole('dialog').getByLabel('Book title').fill(prefix + ' Orchard Revised')
  await b.getByRole('dialog').getByRole('button', { name: 'Save changes' }).click()
  await expect(b.getByRole('dialog')).not.toBeVisible()
  const outdated = await first.request.get(base + '/api/books/' + created[0] + '/duplicates', { headers })
  assert.deepEqual(await outdated.json(), [])
  await a.goto(base + '/#overview')
  await expect(a.getByRole('heading', { name: /A clearer catalog/ })).toBeVisible()
  await a.screenshot({ path: 'test-results/shared-workspace.png', fullPage: true })
  assert.deepEqual(errors, [])
  console.log('Shared smoke passed: two browsers, persisted CRUD, two signed reviewers, confirmed relation, staleness, reload, no browser errors.')
} finally {
  try {
    for (const id of created) {
      const record = await first.request.get(base + '/api/books/' + id, { headers })
      if (record.ok()) {
        const book = await record.json()
        const removal = await first.request.delete(base + '/api/books/' + id + '?revision=' + book.revision, { headers })
        assert.equal(removal.status(), 204)
      }
    }
  } finally { await browser.close() }
}
