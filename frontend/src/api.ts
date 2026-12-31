import type { Appointment, BookingInput, BookingOptions, DayList, Problem } from './api-types'

export type { Appointment, BookingInput, BookingOptions }

/** The server understood the request and refused it. */
export class Refused extends Error {
  constructor(readonly problem: Problem) {
    super(problem.code)
  }
}

/** Nobody knows what happened: no answer, or one that makes no sense. It is safe to ask again with the same key. */
export class NoAnswer extends Error {}

/** For TanStack Query: ask again by itself only when there was no answer. */
export const askAgain = (failures: number, error: Error) => error instanceof NoAnswer && failures < 2

export const getOptions = (slug: string, signal: AbortSignal) =>
  call<BookingOptions>(`${clinic(slug)}/booking-options`, { signal })

export const getDay = (slug: string, branchId: string, date: string, signal: AbortSignal) =>
  call<DayList>(`${clinic(slug)}/appointments?${new URLSearchParams({ branch: branchId, date })}`, { signal })

export const bookVisit = (slug: string, requestKey: string, details: BookingInput) =>
  call<Appointment>(`${clinic(slug)}/appointments`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': requestKey },
    body: JSON.stringify(details),
  })

const clinic = (slug: string) => `/api/v1/orgs/${encodeURIComponent(slug)}`

async function call<Answer>(address: string, request: RequestInit): Promise<Answer> {
  let answer: Response
  let body: unknown
  try {
    answer = await fetch(address, request)
    body = await answer.json()
  } catch (cause) {
    throw new NoAnswer('The server did not answer', { cause })
  }
  if (answer.ok) return body as Answer
  if (answer.status < 500 && isProblem(body)) throw new Refused(body)
  throw new NoAnswer(`The server answered ${answer.status}`)
}

const isProblem = (body: unknown): body is Problem => typeof body === 'object' && body !== null && 'code' in body
