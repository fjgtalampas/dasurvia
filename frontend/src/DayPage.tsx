import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { type Appointment, getDay, getOptions, Refused } from './api'
import { BookingForm } from './BookingForm'
import { addDays, isDate, showDate, showTimes } from './dates'
import { text } from './text'

/** One branch's day: its visits, and the form to book another. */
export function DayPage() {
  const { slug = '' } = useParams()
  const [search, setSearch] = useSearchParams()
  const [formIsOpen, setFormIsOpen] = useState(false)
  const [news, setNews] = useState('')
  const bookButton = useRef<HTMLButtonElement>(null)
  const cache = useQueryClient()

  const options = useQuery({ queryKey: ['options', slug], queryFn: ({ signal }) => getOptions(slug, signal) })
  // Choosing between branches comes with US-013. Until then each clinic has one.
  const branch = options.data?.branches[0]
  const asked = search.get('date')
  const date = isDate(asked) ? asked : branch?.today
  const day = useQuery({
    queryKey: ['day', slug, branch?.id, date],
    queryFn: ({ signal }) => getDay(slug, branch?.id ?? '', date ?? '', signal),
    enabled: branch !== undefined && date !== undefined,
  })

  const clinicName = options.data?.clinicName
  useEffect(() => {
    document.title = [date && showDate(date), clinicName, text.appName].filter(Boolean).join(' · ')
  }, [date, clinicName])

  if (options.error instanceof Refused) return <ClinicNotFound />

  const failed = options.isError ? options : day.isError ? day : undefined
  const canBook = branch && date && date >= branch.today && date <= branch.lastBookableDate

  function goTo(newDate: string) {
    setNews('')
    setSearch({ date: newDate })
  }

  function closeForm() {
    setFormIsOpen(false)
    bookButton.current?.focus()
  }

  function booked(visit: Appointment) {
    // With its date, because the answer may arrive when another day is on the screen.
    setNews(text.booked(visit, showDate(visit.startsAt.slice(0, 10)), showTimes(visit.startsAt, visit.endsAt)))
    refreshDays()
  }

  function refreshDays() {
    void cache.invalidateQueries({ queryKey: ['day', slug] })
  }

  return (
    <main className="mx-auto max-w-3xl p-4 sm:p-8">
      <header className="mb-6">
        <h1 className="text-2xl font-semibold">{clinicName ?? text.appName}</h1>
        {branch && <p className="text-stone-600">{branch.name}</p>}
      </header>

      {date && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <DayButton label={text.previousDay} sign="‹" onClick={() => goTo(addDays(date, -1))} />
            <h2 aria-live="polite" className="min-w-40 text-center text-lg font-semibold">
              {showDate(date)}
            </h2>
            <DayButton label={text.nextDay} sign="›" onClick={() => goTo(addDays(date, 1))} />
          </div>
          {canBook && (
            <button
              ref={bookButton}
              type="button"
              aria-expanded={formIsOpen}
              onClick={() => {
                setNews('')
                setFormIsOpen(true)
              }}
              className="h-11 rounded-md bg-teal-700 px-4 font-medium text-white hover:bg-teal-800"
            >
              {text.bookVisit}
            </button>
          )}
        </div>
      )}

      <p role="status" className="text-teal-900 not-empty:mb-4 not-empty:rounded-md not-empty:bg-teal-50 not-empty:p-3">
        {news}
      </p>

      {failed && (
        <div role="alert" className="mb-4 rounded-lg border border-red-700 bg-red-50 p-4 text-red-900">
          <p className="mb-3">{day.data ? text.refreshFailed : text.loadFailed}</p>
          <button
            type="button"
            onClick={() => failed.refetch()}
            className="h-11 rounded-md border border-red-800 bg-white px-4 font-medium"
          >
            {text.tryAgain}
          </button>
        </div>
      )}
      {day.data ? (
        <Visits visits={day.data.appointments} />
      ) : (
        !failed && <p className="p-4 text-stone-600">{text.loading}</p>
      )}

      {branch && date && !canBook && (
        <p className="mt-4 text-stone-700">
          {text.bookableDays(showDate(branch.today), showDate(branch.lastBookableDate))}
        </p>
      )}
      {formIsOpen && branch && date && options.data && (
        // Only hidden on a day that can't be booked, so what was typed is still there on the way back.
        <div hidden={!canBook}>
          <BookingForm
            slug={slug}
            branchId={branch.id}
            date={date}
            options={options.data}
            onBooked={booked}
            onRefused={refreshDays}
            onClose={closeForm}
          />
        </div>
      )}
    </main>
  )
}

function Visits({ visits }: { visits: Appointment[] }) {
  if (visits.length === 0) {
    return <p className="rounded-lg border border-dashed border-stone-400 p-6 text-center text-stone-700">{text.empty}</p>
  }
  return (
    <ul
      aria-label={text.visits}
      className="divide-y divide-stone-200 overflow-hidden rounded-lg border border-stone-300 bg-white"
    >
      {visits.map((visit) => (
        <li key={visit.id} className="grid gap-x-4 px-4 py-3 sm:grid-cols-[11rem_1fr_1fr_6rem]">
          <span className="font-medium tabular-nums">{showTimes(visit.startsAt, visit.endsAt)}</span>
          <span className="font-medium wrap-anywhere">{visit.client.name}</span>
          <span className="text-stone-700">{visit.service.name}</span>
          <span className="text-stone-700">{visit.practitioner.name}</span>
        </li>
      ))}
    </ul>
  )
}

function DayButton({ label, sign, onClick }: { label: string; sign: string; onClick: () => void }) {
  return (
    <button
      type="button"
      aria-label={label}
      onClick={onClick}
      className="size-11 rounded-md border border-stone-500 bg-white text-xl hover:bg-stone-100"
    >
      <span aria-hidden="true">{sign}</span>
    </button>
  )
}

function ClinicNotFound() {
  return (
    <main className="mx-auto max-w-3xl p-4 sm:p-8">
      <h1 className="text-2xl font-semibold">{text.clinicNotFound}</h1>
      <p className="mt-2 text-stone-700">{text.clinicNotFoundHelp}</p>
    </main>
  )
}
