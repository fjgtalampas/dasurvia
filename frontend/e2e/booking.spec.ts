import { AxeBuilder } from '@axe-core/playwright'
import type { Page } from '@playwright/test'
import { clinic, expect, test } from './clinic'

const api = '**/api/v1/orgs/*/appointments*'

/** TC-01 and Accept when 1. */
test('a booking appears in the list with its usual length, or the length I choose', async ({ day }) => {
  await day.open()
  await expect(day.page.getByText('No visits on this day.')).toBeVisible()

  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  await expect(day.form.getByLabel('Length in minutes')).toHaveValue('60')
  await day.submit()

  await expect(day.page.getByRole('status')).toHaveText(
    `Booked: Client 1 with Ana on ${await shownDate(day.page)}, 9:00 – 10:00 AM.`,
  )
  await expect(day.visits).toHaveCount(1)
  await expect(day.visits.first()).toContainText('9:00 – 10:00 AM')
  await expect(day.visits.first()).toContainText('Client 1')
  await expect(day.visits.first()).toContainText('Therapy')
  await expect(day.visits.first()).toContainText('Ana')

  await day.openForm()
  await day.fill({ client: 'Client 2', service: 'Therapy', with: 'Ben', time: '11:00 AM', length: '90' })
  await day.submit()
  await expect(day.visits.nth(1)).toContainText('11:00 AM – 12:30 PM')
})

/** Accept when 2. The list also catches up, so the other visit can be seen. */
test('a taken time is refused with the reason, and what I typed is kept', async ({ day }) => {
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 2', service: 'Assessment', with: 'Ana', time: '9:30 AM', length: '45' })
  await day.someoneElseBooks({ client: 'Client 1', with: 'Ana', startTime: '09:00', lengthMinutes: 60 })
  await day.submit()

  await expect(day.page.getByRole('alert')).toHaveText('Ana already has a visit at that time. Choose another time.')
  await expect(day.form.getByLabel('Client')).toHaveValue(/.+/)
  await expect(day.form.getByLabel('Client').locator('option:checked')).toHaveText('Client 2')
  await expect(day.form.getByLabel('Service').locator('option:checked')).toHaveText('Assessment')
  await expect(day.form.getByLabel('With').locator('option:checked')).toHaveText('Ana')
  await expect(day.form.getByLabel('Time').locator('option:checked')).toHaveText('9:30 AM')
  await expect(day.form.getByLabel('Length in minutes')).toHaveValue('45')
  await expect(day.visits).toHaveCount(1)

  await day.fill({ time: '10:00 AM' })
  await day.submit()
  await expect(day.visits).toHaveCount(2)
})

/** Accept when 4. */
test('a client who is busy elsewhere is refused with the reason', async ({ day }) => {
  await day.someoneElseBooks({ client: 'Client 1', with: 'Ana', startTime: '09:00', lengthMinutes: 60 })
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ben', time: '9:30 AM' })
  await day.submit()

  await expect(day.page.getByRole('alert')).toHaveText('Client 1 already has a visit at that time. Choose another time.')
})

/** TC-12 and Accept when 6, from the page's side. */
test('a lost answer or a double click never books twice', async ({ day, page }) => {
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  const keys: (string | undefined)[] = []
  let answersToLose = 1
  await page.route(api, async (route) => {
    if (route.request().method() !== 'POST') return route.fallback()
    keys.push(route.request().headers()['idempotency-key'])
    const answer = await route.fetch()
    return answersToLose-- > 0 ? route.abort() : route.fulfill({ response: answer })
  })
  await day.form.getByRole('button', { name: 'Book', exact: true }).dblclick()

  await expect(page.getByRole('status')).toContainText('Booked: Client 1')
  await expect(day.visits).toHaveCount(1)
  expect(keys).toHaveLength(2)
  expect(new Set(keys).size).toBe(1)
})

test('when every answer is lost, the page says so and pressing Book again is safe', async ({ day, page }) => {
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  let losing = true
  await page.route(api, async (route) => {
    if (route.request().method() !== 'POST' || !losing) return route.fallback()
    await route.fetch()
    return route.abort()
  })
  await day.submit()
  await expect(page.getByRole('alert')).toContainText("won't be booked twice", { timeout: 10_000 })

  losing = false
  await day.submit()
  await expect(day.visits).toHaveCount(1)
})

test('when the server hangs, the page says so and pressing Book again is safe', async ({ day, page }) => {
  test.setTimeout(40_000)
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  let hanging = true
  await page.route(api, async (route) => {
    if (!hanging) return route.fallback()
    // The booking is saved, but the page never hears about it.
    if (route.request().method() === 'POST') await route.fetch()
  })
  await day.submit()
  await expect(day.form.getByRole('alert')).toContainText("won't be booked twice", { timeout: 15_000 })
  // The list was asked for again, and that hangs too.
  await expect(page.getByText("The list couldn't be refreshed")).toBeVisible({ timeout: 15_000 })

  hanging = false
  await day.submit()
  await expect(day.visits).toHaveCount(1)
})

test('a late answer leaves the next form alone', async ({ day, page }) => {
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  const answer = await holdBooking(page)
  await day.submit()
  await day.form.getByRole('button', { name: 'Cancel' }).click()
  await day.openForm()
  await day.fill({ client: 'Client 2', service: 'Assessment', with: 'Ben', time: '11:00 AM' })
  answer()

  await expect(page.getByRole('status')).toContainText('Booked: Client 1 with Ana')
  await expect(day.visits).toHaveCount(1)
  await expect(day.form.getByLabel('Client').locator('option:checked')).toHaveText('Client 2')
  await expect(day.form.getByLabel('Time').locator('option:checked')).toHaveText('11:00 AM')
  await day.submit()
  await expect(day.visits).toHaveCount(2)
  await expect(day.form).toBeHidden()
})

test('a late answer says which day was booked when I have moved on', async ({ day, page }) => {
  await day.open()
  await day.openForm()
  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '9:00 AM' })
  const bookedDate = await shownDate(page)
  const answer = await holdBooking(page)
  await day.submit()
  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(page.getByRole('heading', { name: bookedDate, exact: true })).toBeHidden()
  answer()

  await expect(page.getByRole('status')).toHaveText(
    `Booked: Client 1 with Ana on ${bookedDate}, 9:00 – 10:00 AM.`,
  )
  await expect(day.form).toBeVisible()
  await expect(page.getByText('No visits on this day.')).toBeVisible()
})

/** Accept when 10. */
test('only half hours are offered, and passing midnight is explained', async ({ day }) => {
  await day.open()
  await day.openForm()
  const times = await day.form.getByLabel('Time').locator('option:not([value=""])').allTextContents()
  expect(times).toHaveLength(48)
  expect(times.every((time) => /^\d{1,2}:(00|30) [AP]M$/.test(time))).toBe(true)

  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '11:30 PM' })
  await day.submit()
  await expect(day.page.getByRole('alert')).toHaveText('The visit has to end by midnight.')
  await day.fill({ length: '30' })
  await day.submit()
  await expect(day.visits.first()).toContainText('11:30 PM – 12:00 AM')
})

/** Accept when 9. Nothing here uses the mouse. */
test('a visit can be booked with the keyboard alone', async ({ day, page, browserName }) => {
  // Safari moves between all controls with Option and Tab, unless its settings say otherwise.
  const next = browserName === 'webkit' && process.platform === 'darwin' ? 'Alt+Tab' : 'Tab'
  const tabTo = async (name: string, role: 'button' | 'combobox' | 'spinbutton') => {
    const target = page.getByRole(role, { name, exact: true })
    for (let presses = 0; presses < 12; presses++) {
      if (await target.evaluate((element) => element === document.activeElement)) return
      await page.keyboard.press(next)
    }
    await expect(target).toBeFocused()
  }

  // In Safari, Space opens the Mac's own menu, which tests can't reach. So type only up to the first space there.
  const [client, time, shownTimes] =
    browserName === 'webkit' ? ['Client 1', '2:30 AM', '2:30 – 3:25 AM'] : ['Client 3', '2:30 PM', '2:30 – 3:25 PM']
  const choose = (name: string) => page.keyboard.type(browserName === 'webkit' ? name.replace(/ .*/, '') : name)

  await day.open()
  await tabTo('Book a visit', 'button')
  await page.keyboard.press('Enter')
  await expect(day.form.getByLabel('Client')).toBeFocused()
  await choose(client)
  await tabTo('Service', 'combobox')
  await choose('Therapy')
  await tabTo('With', 'combobox')
  await choose('Ben')
  await tabTo('Time', 'combobox')
  await choose(time)
  await tabTo('Length in minutes', 'spinbutton')
  await page.keyboard.press('ArrowDown')
  await expect(day.form.getByLabel('Length in minutes')).toHaveValue('55')
  await tabTo('Book', 'button')
  await page.keyboard.press('Enter')

  await expect(day.visits.first()).toContainText(shownTimes)
  await expect(day.visits.first()).toContainText(client)
  await expect(page.getByRole('button', { name: 'Book a visit' })).toBeFocused()
})

/** TC-09. */
test('every state passes the accessibility check and fits the screen', async ({ day, page }) => {
  await day.open()
  await expect(page.getByText('No visits on this day.')).toBeVisible()
  await expectAccessible(page)

  await day.openForm()
  await expectAccessible(page)

  await day.fill({ client: 'Client 1', service: 'Therapy', with: 'Ana', time: '11:30 PM' })
  await day.submit()
  await expect(page.getByRole('alert')).toBeVisible()
  await expectAccessible(page)

  await day.fill({ time: '9:00 AM' })
  await day.submit()
  await expect(day.visits).toHaveCount(1)
  await expectAccessible(page)
})

test('loading, a failure and trying again are all shown', async ({ day, page }) => {
  let release = () => {}
  const held = new Promise<void>((resolve) => (release = resolve))
  let failing = true
  await page.route(api, async (route) => {
    await held
    return failing ? route.abort() : route.fallback()
  })
  await day.open()
  await expect(page.getByText('Loading the day…')).toBeVisible()
  await expect(page.getByText('No visits on this day.')).toBeHidden()

  release()
  await expect(page.getByRole('alert')).toContainText("The day couldn't be loaded.", { timeout: 10_000 })
  await expect(page.getByText('No visits on this day.')).toBeHidden()
  await expectAccessible(page)

  failing = false
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByText('No visits on this day.')).toBeVisible()
})

test('a failed refresh keeps the list and says it may be old', async ({ day, page }) => {
  await day.someoneElseBooks({ client: 'Client 1', with: 'Ana', startTime: '09:00', lengthMinutes: 60 })
  await day.open()
  await expect(day.visits).toHaveCount(1)
  await day.openForm()
  await day.fill({ client: 'Client 2', service: 'Therapy', with: 'Ana', time: '11:00 AM' })
  let failing = true
  await page.route(api, (route) =>
    failing && route.request().method() === 'GET' ? route.abort() : route.fallback(),
  )
  await day.submit()

  await expect(page.getByRole('status')).toContainText('Booked: Client 2')
  await expect(page.getByRole('alert')).toContainText("The list couldn't be refreshed, so it may be out of date.")
  await expect(day.visits).toHaveCount(1)
  await expectAccessible(page)

  failing = false
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(day.visits).toHaveCount(2)
  await expect(page.getByRole('alert')).toBeHidden()
})

test('looking at a day that cannot be booked keeps what I typed', async ({ day, page }) => {
  await day.open('2026-12-31')
  await day.openForm()
  await day.fill({ client: 'Client 2', service: 'Assessment', with: 'Ben', time: '11:00 AM', length: '45' })
  await page.getByRole('button', { name: 'Previous day' }).click()
  await expect(page.getByText('Visits can be booked from')).toBeVisible()
  await expect(day.form).toBeHidden()

  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(day.form.getByLabel('Client').locator('option:checked')).toHaveText('Client 2')
  await expect(day.form.getByLabel('Time').locator('option:checked')).toHaveText('11:00 AM')
  await expect(day.form.getByLabel('Length in minutes')).toHaveValue('45')
})

test('the day is in the address, and I can move between days', async ({ day, page }) => {
  await day.open('2027-01-31')
  await expect(page.getByRole('heading', { name: 'Sun, 31 Jan 2027' })).toBeVisible()
  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(page.getByRole('heading', { name: 'Mon, 1 Feb 2027' })).toBeVisible()
  expect(new URL(page.url()).searchParams.get('date')).toBe('2027-02-01')
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Mon, 1 Feb 2027' })).toBeVisible()
  await page.goBack()
  await expect(page.getByRole('heading', { name: 'Sun, 31 Jan 2027' })).toBeVisible()
  await page.getByRole('button', { name: 'Previous day' }).click()
  await expect(page.getByRole('heading', { name: 'Sat, 30 Jan 2027' })).toBeVisible()
})

test('it opens on today at the branch, and past days cannot be booked', async ({ day, page }) => {
  await page.goto(`/clinics/${clinic}`)
  await expect(page.getByRole('heading', { name: 'Thu, 31 Dec 2026' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Book a visit' })).toBeVisible()

  await page.getByRole('button', { name: 'Previous day' }).click()
  await expect(page.getByText('Visits can be booked from Thu, 31 Dec 2026 to Fri, 31 Dec 2027.')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Book a visit' })).toBeHidden()
  await day.open('not-a-date')
  await expect(page.getByRole('heading', { name: 'Thu, 31 Dec 2026' })).toBeVisible()
})

test('another clinic looks like one that does not exist', async ({ day, page }) => {
  void day
  await page.goto('/clinics/no-such-clinic')
  await expect(page.getByRole('heading', { name: 'Clinic not found' })).toBeVisible()
  await expectAccessible(page)
})

/** The day in the heading, such as "Mon, 4 Jan 2027". */
const shownDate = (page: Page) => page.getByRole('heading', { name: /^\w{3}, \d/ }).innerText()

/** Keeps the next booking's answer back until the returned function is called. */
async function holdBooking(page: Page) {
  let release = () => {}
  const held = new Promise<void>((resolve) => (release = resolve))
  await page.route(api, async (route) => {
    if (route.request().method() !== 'POST') return route.fallback()
    await held
    return route.fallback()
  })
  return release
}

async function expectAccessible(page: Page) {
  const result = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'])
    .analyze()
  expect(result.violations.map((one) => `${one.id}: ${one.nodes.map((node) => node.target).join(', ')}`)).toEqual([])
  const sticksOut = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  expect(sticksOut, 'pixels wider than the screen').toBeLessThanOrEqual(0)
}
