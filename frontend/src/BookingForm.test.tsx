import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { BookingOptions } from './api'
import { BookingForm } from './BookingForm'

const options: BookingOptions = {
  clinicName: 'Test clinic',
  branches: [
    { id: 'b1', name: 'Main', timeZone: 'Asia/Manila', today: '2026-12-31', lastBookableDate: '2027-12-31' },
  ],
  practitioners: [{ id: 'p1', name: 'Ana' }],
  services: [
    { id: 's1', name: 'Therapy', usualMinutes: 60 },
    { id: 's2', name: 'Assessment', usualMinutes: 30 },
  ],
  clients: [{ id: 'c1', name: 'Client 1' }],
}

const problem = (status: number, code: string, errors?: { field: string; reason: string }[]) =>
  Response.json({ title: 't', status, detail: 'd', code, errors }, { status })

describe('BookingForm', () => {
  const server = vi.fn<typeof fetch>()
  const onBooked = vi.fn<() => void>()
  const onRefused = vi.fn<() => unknown>()
  const onClose = vi.fn<() => void>()
  const user = userEvent.setup()

  const keyOf = (call: number) => new Headers(server.mock.calls[call]?.[1]?.headers).get('Idempotency-Key')
  const book = () => user.click(screen.getByRole('button', { name: 'Book' }))

  const queries = new QueryClient()
  const formOn = (date: string) => (
    <QueryClientProvider client={queries}>
      <BookingForm
        slug="test"
        branchId="b1"
        date={date}
        options={options}
        onBooked={onBooked}
        onRefused={onRefused}
        onClose={onClose}
      />
    </QueryClientProvider>
  )
  let showDay: (date: string) => void
  let removeForm: () => void

  beforeEach(async () => {
    server.mockReset()
    onBooked.mockReset()
    onRefused.mockReset()
    onClose.mockReset()
    vi.stubGlobal('fetch', server)
    const { rerender, unmount } = render(formOn('2027-01-04'))
    removeForm = unmount
    showDay = (date) => rerender(formOn(date))
    await user.selectOptions(screen.getByLabelText('Client'), 'Client 1')
    await user.selectOptions(screen.getByLabelText('Service'), 'Therapy')
    await user.selectOptions(screen.getByLabelText('With'), 'Ana')
    await user.selectOptions(screen.getByLabelText('Time'), '9:00 AM')
  })

  it("starts at the service's usual length, which can be changed", async () => {
    const length = screen.getByLabelText('Length in minutes')
    expect(length).toHaveValue(60)
    await user.selectOptions(screen.getByLabelText('Service'), 'Assessment')
    expect(length).toHaveValue(30)
    await user.clear(length)
    await user.type(length, '45')

    server.mockResolvedValue(Response.json({}, { status: 201 }))
    await book()

    await waitFor(() => expect(onBooked).toHaveBeenCalledOnce())
    expect(onClose).toHaveBeenCalledOnce()
    expect(JSON.parse(String(server.mock.calls[0]?.[1]?.body))).toEqual({
      branchId: 'b1',
      practitionerId: 'p1',
      clientId: 'c1',
      serviceId: 's2',
      date: '2027-01-04',
      startTime: '09:00',
      lengthMinutes: 45,
    })
  })

  it('uses the same key for the same details, and a new one when they change', async () => {
    server.mockImplementation(async () => problem(409, 'slot_taken'))
    await book()
    await screen.findByRole('alert')
    await book()
    await waitFor(() => expect(server).toHaveBeenCalledTimes(2))
    expect(keyOf(1)).toBe(keyOf(0))

    await user.selectOptions(screen.getByLabelText('Time'), '9:30 AM')
    await book()
    await waitFor(() => expect(server).toHaveBeenCalledTimes(3))
    expect(keyOf(2)).not.toBe(keyOf(0))
  })

  it('sends a double click once', async () => {
    server.mockImplementation(() => new Promise(() => {}))
    await user.dblClick(screen.getByRole('button', { name: 'Book' }))
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(server).toHaveBeenCalledOnce()
  })

  it.each([
    ['the details change', () => user.selectOptions(screen.getByLabelText('Time'), '9:30 AM')],
    ['the day changes', () => showDay('2027-01-05')],
    ['the form is cancelled', () => removeForm()],
  ])('reports a late answer but closes nothing when %s meanwhile', async (_, change) => {
    const held = Promise.withResolvers<Response>()
    server.mockReturnValue(held.promise)
    await book()
    await change()
    held.resolve(Response.json({}, { status: 201 }))

    await waitFor(() => expect(onBooked).toHaveBeenCalledOnce())
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(onClose).not.toHaveBeenCalled()
  })

  it('says so when the server takes too long, even if the list is stuck too', async () => {
    const limit = new AbortController()
    const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(limit.signal)
    onRefused.mockReturnValue(new Promise(() => {}))
    server.mockImplementation(
      (_, request) =>
        new Promise((_resolve, reject) => request?.signal?.addEventListener('abort', () => reject(request.signal?.reason))),
    )
    await book()
    expect(timeout).toHaveBeenCalledWith(10_000)
    limit.abort()

    expect(await screen.findByRole('alert')).toHaveTextContent("The server didn't answer.")
    expect(server).toHaveBeenCalledOnce()
    timeout.mockRestore()

    server.mockResolvedValue(Response.json({}, { status: 201 }))
    await book()
    await waitFor(() => expect(onBooked).toHaveBeenCalledOnce())
    expect(keyOf(1)).toBe(keyOf(0))
  })

  it('drops the message when the day changes, and keeps the choices', async () => {
    server.mockImplementation(async () => problem(409, 'slot_taken'))
    await book()
    await screen.findByRole('alert')
    showDay('2027-01-05')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Time')).toBeValid()
    expect(screen.getByLabelText('Client')).toHaveDisplayValue('Client 1')
  })

  it('drops the message once a detail changes, because it was about the old ones', async () => {
    server.mockImplementation(async () => problem(409, 'slot_taken'))
    await book()
    await screen.findByRole('alert')
    await user.selectOptions(screen.getByLabelText('Time'), '9:30 AM')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Time')).toBeValid()
  })

  it.each([
    [problem(409, 'slot_taken'), 'Time', 'Ana already has a visit at that time. Choose another time.'],
    [problem(409, 'client_busy'), 'Client', 'Client 1 already has a visit at that time. Choose another time.'],
    [
      problem(400, 'validation_failed', [{ field: 'startTime', reason: 'start_not_on_half_hour' }]),
      'Time',
      'Visits start on the hour or half hour.',
    ],
    [
      problem(400, 'validation_failed', [{ field: 'lengthMinutes', reason: 'past_midnight' }]),
      'Length in minutes',
      'The visit has to end by midnight.',
    ],
    [
      problem(404, 'not_found', [{ field: 'practitionerId', reason: 'not_found' }]),
      'With',
      'This choice is no longer available. Reload the page.',
    ],
  ])('explains a refusal and marks the field (%#)', async (answer, field, message) => {
    server.mockResolvedValue(answer)
    await book()

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent(message)
    const control = screen.getByLabelText(field)
    expect(control).toBeInvalid()
    expect(control).toHaveAccessibleDescription(message)
    expect(screen.getByLabelText('Client')).toHaveDisplayValue('Client 1')
    expect(onBooked).not.toHaveBeenCalled()
  })
})
