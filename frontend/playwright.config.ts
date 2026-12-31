import { defineConfig, devices } from '@playwright/test'

// BrowserIT.java starts the app with its own database and passes the address. Never your local one.
const baseURL = process.env['DASURVIA_URL']
if (!baseURL) throw new Error('Run the browser tests with "./mvnw verify" in backend/, which starts the app for them')

export default defineConfig({
  testDir: 'e2e',
  outputDir: 'test-results',
  forbidOnly: true,
  // A flaky test is fixed or removed, never tried again until it passes.
  retries: 0,
  fullyParallel: true,
  workers: 4,
  timeout: 20_000,
  expect: { timeout: 5_000 },
  reporter: [['list']],
  // Far from the clinic's own time zone, so a page that used the browser's would show wrong times.
  use: { baseURL, timezoneId: 'America/New_York', trace: 'retain-on-failure', screenshot: 'only-on-failure' },
  // NFR-04. Edge uses the same engine as Chrome.
  projects: [
    { name: 'chrome-1280', use: { ...devices['Desktop Chrome'], viewport: { width: 1280, height: 800 } } },
    { name: 'chrome-375', use: { ...devices['Desktop Chrome'], viewport: { width: 375, height: 700 } } },
    { name: 'firefox-1280', use: { ...devices['Desktop Firefox'], viewport: { width: 1280, height: 800 } } },
    { name: 'safari-375', use: { ...devices['Desktop Safari'], viewport: { width: 375, height: 700 } } },
  ],
})
