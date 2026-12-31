import { expect, test as base, type Locator, type Page } from '@playwright/test'

export const clinic = process.env['DASURVIA_CLINIC'] ?? ''
const address = `/api/v1/orgs/${clinic}`

type Named = { id: string; name: string }
type Options = { branches: Named[]; practitioners: Named[]; services: Named[]; clients: Named[] }

export class DayPage {
  readonly form: Locator
  readonly visits: Locator

  constructor(
    readonly page: Page,
    readonly date: string,
  ) {
    this.form = page.getByRole('form')
    this.visits = page.getByRole('list', { name: 'Visits' }).getByRole('listitem')
  }

  async open(date = this.date) {
    await this.page.goto(`/clinics/${clinic}?date=${date}`)
  }

  async openForm() {
    await this.page.getByRole('button', { name: 'Book a visit' }).click()
    await expect(this.form).toBeVisible()
  }

  async fill(details: { client?: string; service?: string; with?: string; time?: string; length?: string }) {
    if (details.client) await this.form.getByLabel('Client').selectOption({ label: details.client })
    if (details.service) await this.form.getByLabel('Service').selectOption({ label: details.service })
    if (details.with) await this.form.getByLabel('With').selectOption({ label: details.with })
    if (details.time) await this.form.getByLabel('Time').selectOption({ label: details.time })
    if (details.length) await this.form.getByLabel('Length in minutes').fill(details.length)
  }

  async submit() {
    await this.form.getByRole('button', { name: 'Book', exact: true }).click()
  }

  async options(): Promise<Options> {
    return (await this.page.request.get(`${address}/booking-options`)).json()
  }

  /** Someone else at the clinic books, while this page doesn't know about it. */
  async someoneElseBooks(details: { client: string; with: string; startTime: string; lengthMinutes: number }) {
    const options = await this.options()
    const id = (list: Named[], name?: string) => (name ? list.find((one) => one.name === name) : list[0])?.id
    const answer = await this.page.request.post(`${address}/appointments`, {
      headers: { 'Idempotency-Key': crypto.randomUUID() },
      data: {
        branchId: id(options.branches),
        practitionerId: id(options.practitioners, details.with),
        clientId: id(options.clients, details.client),
        serviceId: id(options.services),
        date: this.date,
        startTime: details.startTime,
        lengthMinutes: details.lengthMinutes,
      },
    })
    expect(answer.status()).toBe(201)
  }
}

export const test = base.extend<{ day: DayPage }>({
  day: async ({ page }, provide, testInfo) => {
    const problems: string[] = []
    page.on('pageerror', (error) => problems.push(error.message))
    page.on('console', (message) => {
      // Browsers log every refused request by themselves. Those are part of some tests.
      if (message.type() === 'error' && !/Failed to load resource|the server responded/i.test(message.text())) {
        problems.push(message.text())
      }
    })

    // All tests share one clinic, so each books on a day of its own. Its line in the file makes it unique.
    const project = testInfo.config.projects.findIndex((one) => one.name === testInfo.project.name)
    const date = new Date(Date.UTC(2027, 0, 4 + project * 80 + Math.floor(testInfo.line / 5)))
    await provide(new DayPage(page, date.toISOString().slice(0, 10)))

    expect(problems, 'errors in the browser console').toEqual([])
  },
})

export { expect }
