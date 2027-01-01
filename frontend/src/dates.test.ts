import { describe, expect, it } from 'vitest'
import { addDays, halfHours, isDate, showDate, showTime, showTimes } from './dates'

describe('dates', () => {
  it.each([
    ['2027-01-04', 'Mon, 4 Jan 2027'],
    ['2026-12-31', 'Thu, 31 Dec 2026'],
    ['2028-02-29', 'Tue, 29 Feb 2028'],
    ['2027-09-06', 'Mon, 6 Sep 2027'],
  ])('shows %s as %s', (date, shown) => expect(showDate(date)).toBe(shown))

  it.each([
    ['2026-12-31', 1, '2027-01-01'],
    ['2028-02-28', 1, '2028-02-29'],
    ['2027-03-01', -1, '2027-02-28'],
    // Days when clocks change in New York.
    ['2027-03-14', 1, '2027-03-15'],
    ['2027-11-07', 1, '2027-11-08'],
  ])('%s and %i day is %s', (date, days, result) => expect(addDays(date, days)).toBe(result))

  it.each([
    ['2027-01-04', true],
    ['2027-02-30', false],
    ['2027-1-4', false],
    ['tomorrow', false],
    ['', false],
    [null, false],
  ])('knows whether %s is a date', (text, answer) => expect(isDate(text)).toBe(answer))
})

describe('times', () => {
  it.each([
    ['00:00', '12:00 AM'],
    ['00:30', '12:30 AM'],
    ['09:00', '9:00 AM'],
    ['12:00', '12:00 PM'],
    ['23:30', '11:30 PM'],
  ])('shows %s as %s', (time, shown) => expect(showTime(time)).toBe(shown))

  it("shows a visit in the branch's time, wherever the browser is", () => {
    expect(showTimes('2027-01-04T09:00:00+08:00', '2027-01-04T10:00:00+08:00')).toBe('9:00 – 10:00 AM')
    expect(showTimes('2027-01-04T11:00:00-05:00', '2027-01-04T12:30:00-05:00')).toBe('11:00 AM – 12:30 PM')
    expect(showTimes('2027-01-04T23:30:00+08:00', '2027-01-05T00:00:00+08:00')).toBe('11:30 PM – 12:00 AM')
  })

  it('offers every half hour of a day, and nothing else', () => {
    expect(halfHours).toHaveLength(48)
    expect(halfHours.slice(0, 3)).toEqual(['00:00', '00:30', '01:00'])
    expect(halfHours.at(-1)).toBe('23:30')
  })
})
