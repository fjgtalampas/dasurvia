import { useMutation } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useEffect, useId, useRef, useState } from 'react'
import { type Appointment, askAgain, type BookingInput, type BookingOptions, bookVisit, NoAnswer, Refused } from './api'
import { halfHours, showDate, showTime } from './dates'
import { text } from './text'

type Field = 'clientId' | 'serviceId' | 'practitionerId' | 'startTime' | 'lengthMinutes'
type Complaint = { field?: Field; message: string }

type Props = {
  slug: string
  branchId: string
  date: string
  options: BookingOptions
  onBooked: (visit: Appointment) => void
  /** The list may be out of date, for example when someone else took the time. */
  onRefused: () => void
  onClose: () => void
}

export function BookingForm({ slug, branchId, date, options, onBooked, onRefused, onClose }: Props) {
  const [values, setValues] = useState({
    clientId: '',
    serviceId: '',
    practitionerId: '',
    startTime: '',
    lengthMinutes: '',
  })
  const id = useId()
  const form = useRef<HTMLFormElement>(null)
  const sending = useRef(false)
  const lastRequest = useRef({ details: '', key: '' })
  const details = { ...values, branchId, date, lengthMinutes: Number(values.lengthMinutes) }
  const stillShows = (sent: BookingInput) => JSON.stringify(sent) === JSON.stringify(details)

  useEffect(() => form.current?.querySelector('select')?.focus(), [])

  const booking = useMutation({
    mutationFn: (sent: { key: string; details: BookingInput }) => bookVisit(slug, sent.key, sent.details),
    networkMode: 'always',
    retry: askAgain,
    retryDelay: 500,
    onSuccess: (visit, sent) => {
      onBooked(visit)
      // A late answer must not close a form that has been cancelled or changed since.
      if (form.current && stillShows(sent.details)) onClose()
    },
    onError: () => {
      // Not returned, or the message would wait for the list to refresh.
      onRefused()
    },
    onSettled: () => {
      sending.current = false
    },
  })
  // A message about one day or time says nothing about the next.
  const complaint = booking.error && stillShows(booking.variables.details) ? explain(booking.error) : undefined

  function submit(event: FormEvent) {
    event.preventDefault()
    // A double click arrives before the page can show that it is busy.
    if (sending.current) return
    sending.current = true
    booking.mutate({ key: keyForDetails(), details })
  }

  /** The same details keep their key, so pressing Book again after a lost answer can't book twice (INV-06). */
  function keyForDetails() {
    const written = JSON.stringify(details)
    if (lastRequest.current.details !== written) {
      lastRequest.current = { details: written, key: crypto.randomUUID() }
    }
    return lastRequest.current.key
  }

  function explain(error: Error): Complaint {
    if (error instanceof NoAnswer) return { message: text.refused.noAnswer }
    if (!(error instanceof Refused)) return { message: text.refused.other }
    const { code, errors } = error.problem
    const sent = booking.variables?.details
    if (code === 'slot_taken') {
      return { field: 'startTime', message: text.refused.busy(nameOf(options.practitioners, sent?.practitionerId)) }
    }
    if (code === 'client_busy') {
      return { field: 'clientId', message: text.refused.busy(nameOf(options.clients, sent?.clientId)) }
    }
    const first = errors?.[0]
    if (!first) return { message: text.refused.other }
    const message = text.refused.reasons[first.reason]
    return isField(first.field) ? { field: first.field, message } : { message }
  }

  const set = (change: Partial<typeof values>) => setValues((before) => ({ ...before, ...change }))

  /** What each control needs, including the link to the message when the server complained about it. */
  const control = (field: Field) => ({
    id: `${id}-${field}`,
    className: 'h-11 w-full rounded-md border border-stone-500 bg-white px-3 text-base aria-invalid:border-red-700',
    required: true,
    value: values[field],
    'aria-invalid': complaint?.field === field,
    'aria-describedby': complaint?.field === field ? `${id}-complaint` : undefined,
  })

  const labelled = (field: Field, label: string, child: ReactNode) => (
    <div>
      <label htmlFor={`${id}-${field}`} className="mb-1 block text-sm font-medium">
        {label}
      </label>
      {child}
    </div>
  )

  return (
    <form
      ref={form}
      onSubmit={submit}
      aria-labelledby={`${id}-title`}
      className="mt-6 rounded-lg border border-stone-300 bg-white p-4 sm:p-6"
    >
      <h2 id={`${id}-title`} className="mb-4 text-lg font-semibold">
        {text.bookVisitOn(showDate(date))}
      </h2>
      <div className="grid gap-4 sm:grid-cols-2">
        {labelled(
          'clientId',
          text.form.client,
          <select {...control('clientId')} onChange={(event) => set({ clientId: event.target.value })}>
            <Choices of={options.clients} />
          </select>,
        )}
        {labelled(
          'serviceId',
          text.form.service,
          <select
            {...control('serviceId')}
            onChange={(event) => {
              const service = options.services.find((one) => one.id === event.target.value)
              set({ serviceId: event.target.value, lengthMinutes: String(service?.usualMinutes ?? '') })
            }}
          >
            <Choices of={options.services} />
          </select>,
        )}
        {labelled(
          'practitionerId',
          text.form.practitioner,
          <select {...control('practitionerId')} onChange={(event) => set({ practitionerId: event.target.value })}>
            <Choices of={options.practitioners} />
          </select>,
        )}
        <div className="grid grid-cols-2 items-end gap-4">
          {labelled(
            'startTime',
            text.form.time,
            <select {...control('startTime')} onChange={(event) => set({ startTime: event.target.value })}>
              <Choices of={halfHours.map((time) => ({ id: time, name: showTime(time) }))} />
            </select>,
          )}
          {labelled(
            'lengthMinutes',
            text.form.length,
            <input
              {...control('lengthMinutes')}
              type="number"
              min={5}
              max={480}
              step={5}
              onChange={(event) => set({ lengthMinutes: event.target.value })}
            />,
          )}
        </div>
      </div>
      {complaint && (
        <p
          id={`${id}-complaint`}
          role="alert"
          className="mt-4 rounded-md border-l-4 border-red-700 bg-red-50 px-3 py-2 text-red-900"
        >
          {complaint.message}
        </p>
      )}
      <div className="mt-6 flex gap-3">
        <button
          type="submit"
          aria-disabled={booking.isPending}
          className="h-11 rounded-md bg-teal-700 px-6 font-medium text-white hover:bg-teal-800 aria-disabled:bg-stone-600"
        >
          {booking.isPending ? text.form.booking : text.form.book}
        </button>
        <button
          type="button"
          onClick={onClose}
          className="h-11 rounded-md border border-stone-500 bg-white px-4 font-medium hover:bg-stone-100"
        >
          {text.form.cancel}
        </button>
      </div>
    </form>
  )
}

function Choices({ of }: { of: { id: string; name: string }[] }) {
  return (
    <>
      <option value="">{text.form.choose}</option>
      {of.map((choice) => (
        <option key={choice.id} value={choice.id}>
          {choice.name}
        </option>
      ))}
    </>
  )
}

const nameOf = (list: { id: string; name: string }[], id?: string) => list.find((one) => one.id === id)?.name ?? ''

const isField = (name: string): name is Field =>
  ['clientId', 'serviceId', 'practitionerId', 'startTime', 'lengthMinutes'].includes(name)
