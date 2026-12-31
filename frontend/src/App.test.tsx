import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { App } from './App'
import { text } from './text'

describe('App', () => {
  it('says the server is running when its health check answers UP', async () => {
    const fetch = vi.fn<typeof globalThis.fetch>(async () => Response.json({ status: 'UP' }))
    vi.stubGlobal('fetch', fetch)

    render(<App />)

    expect(screen.getByRole('heading', { name: text.appName })).toBeVisible()
    expect(await screen.findByText(text.server.up)).toBeVisible()
    expect(fetch).toHaveBeenCalledWith('/actuator/health', expect.anything())
  })

  it.each([
    ['answers with an error', async () => Response.json({ status: 'DOWN' }, { status: 503 })],
    ['cannot be reached', async () => Promise.reject(new TypeError('Failed to fetch'))],
  ])('says so when the server %s', async (_case, fetch) => {
    vi.stubGlobal('fetch', vi.fn<typeof globalThis.fetch>(fetch))

    render(<App />)

    expect(await screen.findByText(text.server.down)).toBeVisible()
  })
})
