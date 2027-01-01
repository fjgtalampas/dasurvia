import type { Appointment } from './api'

/** Every word the page shows, in one place, so that Filipino can be added later (NFR-05). */
export const text = {
  appName: 'Dasurvia',
  previousDay: 'Previous day',
  nextDay: 'Next day',
  visits: 'Visits',
  loading: 'Loading the day…',
  empty: 'No visits on this day.',
  loadFailed: "The day couldn't be loaded.",
  refreshFailed: "The list couldn't be refreshed, so it may be out of date.",
  tryAgain: 'Try again',
  bookVisit: 'Book a visit',
  bookVisitOn: (date: string) => `Book a visit on ${date}`,
  bookableDays: (first: string, last: string) => `Visits can be booked from ${first} to ${last}.`,
  booked: (visit: Appointment, date: string, times: string) =>
    `Booked: ${visit.client.name} with ${visit.practitioner.name} on ${date}, ${times}.`,
  clinicNotFound: 'Clinic not found',
  clinicNotFoundHelp: "It doesn't exist, or you can't use it. Check the address.",
  form: {
    client: 'Client',
    service: 'Service',
    practitioner: 'With',
    time: 'Time',
    length: 'Length in minutes',
    choose: 'Choose…',
    book: 'Book',
    booking: 'Booking…',
    cancel: 'Cancel',
  },
  refused: {
    busy: (name: string) => `${name} already has a visit at that time. Choose another time.`,
    noAnswer: "The server didn't answer. Press Book to try again. The visit won't be booked twice.",
    other: "This couldn't be booked. Check the details and try again.",
    reasons: {
      not_found: 'This choice is no longer available. Reload the page.',
      missing_or_malformed: 'This is missing or not valid.',
      start_not_on_half_hour: 'Visits start on the hour or half hour.',
      time_does_not_exist: 'The clock skips this time on that day. Choose another time.',
      length_not_allowed: 'The length must be 5 minutes to 8 hours, in steps of 5 minutes.',
      past_midnight: 'The visit has to end by midnight.',
      day_too_early: 'This day has passed. Choose today or later.',
      day_too_late: 'This day is more than 12 months ahead.',
    },
  },
}
