import { expect, test, type Page } from '@playwright/test'

const alice = { id: 1, name: 'Alice', email: 'alice@example.org', created: 1, joined: 0, completed: 0 }
const bob = { ...alice, id: 2, name: 'Bob', email: 'bob@example.org' }
const trip = { id: 7, title: 'Kyoto', cities: [], state: 'SCHEDULING', role: 'MEMBER' }

// Both tabs share the server session. Keep all requests inside this test context.
async function setup(page: Page, account: typeof alice | null = alice) {
  const state = { account, trips: [trip], previews: [] as string[], joins: [] as unknown[] }
  await page.context().addInitScript(() => localStorage.setItem('tripsync.locale', 'en'))
  await page.context().route('**/api/v1/**', async route => {
    const request = route.request()
    const path = new URL(request.url()).pathname.slice('/api/v1'.length)
    if (path === '/session') {
      if (request.method() === 'DELETE') {
        state.account = null
        return route.fulfill({ status: 204 })
      }
      if (request.method() === 'POST') state.account = bob
      return route.fulfill({ json: {
        account: state.account, admin: state.account?.id === alice.id, csrf: 'session-' + state.account?.id
      } })
    }
    if (path === '/trips') return route.fulfill({ json: state.trips })
    if (path === '/notifications') return route.fulfill({ json: { unread: 0, items: [] } })
    if (path === '/invitations/resolve') {
      const { token } = request.postDataJSON()
      state.previews.push(token)
      if (token === 'old') return route.fulfill({ status: 404, json: { code: 'INVITATION_INVALID' } })
      return route.fulfill({ json: {
        title: trip.title, start: '2027-02-01', end: '2027-02-03', selected: token === 'fixed'
      } })
    }
    if (path === '/invitations/join') {
      state.joins.push(request.postDataJSON())
      if (state.trips.length) return route.fulfill({ status: 409, json: { code: 'ALREADY_MEMBER' } })
      state.trips = [trip]
      return route.fulfill({ status: 201, json: trip })
    }
    return route.fulfill({ status: 404, json: {} })
  })
  return state
}

async function signIn(page: Page) {
  await page.getByLabel('Email', { exact: true }).fill(bob.email)
  await page.getByLabel('Password', { exact: true }).fill('test-password')
  await page.locator('form button[type=submit]').click()
}

test('other tabs follow sign-out and sign-in without retaining profile or navigation data', async ({ page, context }) => {
  const state = await setup(page)
  await page.goto('/profile')
  await expect(page.getByText(alice.email)).toBeVisible()
  const other = await context.newPage()
  await other.goto('/trips')
  await other.getByRole('button', { name: 'Sign out' }).click()
  await expect(page).toHaveURL(/\/auth$/)
  await expect(page.getByText(alice.email)).toHaveCount(0)
  state.trips = [{ ...trip, title: 'Osaka' }]
  await signIn(other)
  await expect(page).toHaveURL(/\/trips$/)
  const rail = page.getByRole('navigation')
  await expect(rail).toContainText('Bob')
  await expect(rail).toContainText('Osaka')
  await expect(rail).not.toContainText(/Alice|Kyoto|Admin/)
  state.account = { ...bob, joined: 3 }
  await rail.getByText('Profile').click()
  await expect(page.getByText(bob.email)).toBeVisible()
  await expect(page.locator('.ts-metric b')).toHaveText(['1', '3', '0'])
})

test('on focus an older response cannot undo an account switch', async ({ page }) => {
  const state = await setup(page)
  await page.goto('/trips')
  await expect(page.getByRole('navigation')).toContainText('Alice')
  const delayed = page.waitForRequest('**/api/v1/session')
  await page.route('**/api/v1/session', async route => {
    await page.waitForURL('**/trips')
    await route.fulfill({ json: { account: alice, admin: true, csrf: 'old' } })
  }, { times: 1 })
  await page.getByRole('navigation').getByText('Profile').click()
  await delayed
  state.account = bob
  state.trips = []
  await page.evaluate(() => window.dispatchEvent(new Event('focus')))
  await expect(page).toHaveURL(/\/trips$/)
  await expect(page.getByRole('navigation')).toContainText('Bob')
  await expect(page.getByRole('navigation')).not.toContainText(/Alice|Kyoto/)
})

test('a rejected profile update cannot be replayed under a different account', async ({ page }) => {
  const state = await setup(page)
  let writes = 0
  await page.route('**/api/v1/me', route => {
    writes++
    state.account = bob
    return route.fulfill({ status: 403, json: { code: 'CSRF_INVALID' } })
  })
  await page.goto('/profile')
  await page.getByLabel('Display name').fill('Alice Smith')
  await page.getByText('Save display name').click()
  await expect(page).toHaveURL(/\/trips$/)
  await expect(page.getByRole('navigation')).toContainText('Bob')
  expect(writes).toBe(1)
})

test('entering a code requires a fresh preview and explicit date acceptance', async ({ page }) => {
  const state = await setup(page)
  state.trips = []
  await page.goto('/trips')
  const join = page.getByRole('button', { name: 'Join trip', exact: true })
  await join.click()
  const input = page.getByLabel('Invitation code')
  const preview = page.getByRole('button', { name: 'Preview trip' })
  await input.fill('   ')
  await expect(preview).toBeDisabled()
  await input.fill('old')
  await preview.click()
  await expect(page.getByRole('alert')).toContainText('invalid')
  await input.fill('  fixed  ')
  await preview.click()
  await expect(page.getByText(/Kyoto.*2027-02-01/)).toBeVisible()
  const checks = page.getByRole('checkbox')
  await checks.first().check()
  await expect(join).toBeDisabled()
  await checks.last().check()
  await expect(join).toBeEnabled()
  await input.fill('flexible')
  await expect(checks).toHaveCount(0)
  await preview.click()
  await expect(checks).toHaveCount(1)
  await expect(join).toBeDisabled()
  expect(state.joins).toEqual([])
  await checks.first().check()
  await join.click()
  await expect(page).toHaveURL(/\/trips\/7$/)
  expect(state.previews).toEqual(['old', 'fixed', 'flexible'])
  expect(state.joins).toEqual([{ token: 'flexible', confirm: true, acceptDates: false }])
})

test('a late preview cannot replace a new code and closed trips reject joining', async ({ page }) => {
  await setup(page)
  await page.goto('/trips')
  await page.getByRole('button', { name: 'Join trip' }).click()
  const input = page.getByLabel('Invitation code')
  const preview = page.getByRole('button', { name: 'Preview trip' })
  const pending = page.waitForRequest('**/invitations/resolve')
  await page.route('**/invitations/resolve', async route => {
    await page.getByText('Kyoto', { exact: true }).waitFor()
    await route.fulfill({ json: { title: 'Old trip', selected: true } })
  }, { times: 1 })
  await input.fill('first')
  await preview.click()
  await pending
  await input.fill('second')
  await preview.click()
  await expect(page.getByRole('checkbox')).toHaveCount(1)
  await page.route('**/invitations/join', route =>
    route.fulfill({ status: 409, json: { code: 'STATE_NOT_ALLOWED' } }))
  await page.getByRole('checkbox').check()
  await page.getByRole('button', { name: 'Join trip' }).click()
  await expect(page.getByRole('alert')).toContainText('no longer accepting')
  await expect(page.getByText('Old trip')).toHaveCount(0)
})

test('a signed-out link returns to preview after login and explains an existing membership', async ({ page }) => {
  const state = await setup(page, null)
  await page.goto('/invite?token=fixed')
  await page.getByRole('button', { name: 'Sign in / register' }).click()
  expect(state.previews).toEqual([])
  await signIn(page)
  await expect(page.getByText(/Kyoto.*2027-02-01/)).toBeVisible()
  for (const check of await page.getByRole('checkbox').all()) await check.check()
  await page.getByRole('button', { name: 'Join trip' }).click()
  await expect(page.getByRole('alert')).toContainText('already joined')
  expect(state.joins).toEqual([{ token: 'fixed', confirm: true, acceptDates: true }])
  await expect(page.getByLabel('Invitation code')).toBeVisible()
})
