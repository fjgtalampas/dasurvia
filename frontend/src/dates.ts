/**
 * Dates are "2027-01-04" and times "09:30", always as the branch's calendar and clock show them. Nothing here uses the
 * browser's own time zone, because the person booking may be somewhere else.
 */

const DAY = 24 * 60 * 60 * 1000

// American names, because British ones shorten September to "Sept" in some browsers. showDate decides the order.
const dateParts = new Intl.DateTimeFormat('en-US', {
  weekday: 'short',
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
})

/** Every time a visit can start (BR-16). */
export const halfHours = Array.from(
  { length: 48 },
  (_, index) => `${String(Math.floor(index / 2)).padStart(2, '0')}:${index % 2 ? '30' : '00'}`,
)

export function isDate(text: string | null): text is string {
  if (!text || !/^\d{4}-\d{2}-\d{2}$/.test(text)) return false
  const time = Date.parse(`${text}T00:00:00Z`)
  return !Number.isNaN(time) && new Date(time).toISOString().startsWith(text)
}

export function addDays(date: string, days: number): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) + days * DAY).toISOString().slice(0, 10)
}

/** "Mon, 4 Jan 2027" */
export function showDate(date: string): string {
  const parts = Object.fromEntries(
    dateParts.formatToParts(new Date(`${date}T00:00:00Z`)).map((part) => [part.type, part.value]),
  )
  return `${parts['weekday']}, ${parts['day']} ${parts['month']} ${parts['year']}`
}

/** "9:30 AM" */
export function showTime(time: string): string {
  const [hour = 0, minute = 0] = time.split(':').map(Number)
  return `${hour % 12 || 12}:${String(minute).padStart(2, '0')} ${hour < 12 ? 'AM' : 'PM'}`
}

/** "9:00 – 10:00 AM". The API's times already carry the branch's own clock time in front of the offset. */
export function showTimes(startsAt: string, endsAt: string): string {
  const start = showTime(startsAt.slice(11, 16))
  const end = showTime(endsAt.slice(11, 16))
  const sameHalf = start.slice(-2) === end.slice(-2)
  return `${sameHalf ? start.slice(0, -3) : start} – ${end}`
}
