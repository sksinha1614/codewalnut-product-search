import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { App } from './App'
import { SearchResults } from './SearchResults'
import type { SearchResult } from './api'

interface PendingRequest {
  params: URLSearchParams
  respond: (status: number, body: unknown) => Promise<void>
  fail: () => Promise<void>
}

/** Requests in the order they were sent. Each waits until the test answers it. */
let requests: PendingRequest[]

beforeEach(() => {
  vi.useFakeTimers()
  requests = []
  // Ignores the abort signal on purpose, so late responses really do arrive.
  vi.stubGlobal('fetch', (url: string) => {
    const { promise, resolve, reject } = Promise.withResolvers<Response>()
    requests.push({
      params: new URL(url, 'http://localhost').searchParams,
      respond: (status, body) => act(async () => resolve(new Response(JSON.stringify(body), { status }))),
      fail: () => act(async () => reject(new TypeError('Failed to fetch'))),
    })
    return promise
  })
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.useRealTimers()
})

function resultNamed(name: string, overrides: Partial<SearchResult> = {}): SearchResult {
  return {
    items: [{ id: 'FIX-001', name, category: 'TOOLS', priceCents: 10000 }],
    page: 0,
    size: 20,
    total: 45,
    totalPages: 3,
    ...overrides,
  }
}

const type = (value: string) =>
  fireEvent.change(screen.getByLabelText('Product name starts with'), { target: { value } })
const wait = (ms: number) => act(async () => vi.advanceTimersByTime(ms))
const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name })

test('shows loading, then results with the total and price in dollars', async () => {
  render(<App />)
  expect(screen.getByRole('status').textContent).toBe('Searching…')

  await requests[0].respond(200, resultNamed('Alpha Drill'))

  expect(screen.getByRole('status').textContent).toBe('45 products found')
  expect(screen.getByText('Alpha Drill')).toBeTruthy()
  expect(screen.getByText('$100.00')).toBeTruthy()
})

test('sends one request after typing pauses', async () => {
  render(<App />)
  type('a')
  await wait(200)
  type('a+')
  await wait(200)
  type('a+b')
  await wait(299)
  expect(requests).toHaveLength(1)

  await wait(1)
  expect(requests).toHaveLength(2)
  expect(requests[1].params.get('q')).toBe('a+b')
})

test('ignores an older response that arrives after a newer one', async () => {
  render(<App />)
  type('alpha')
  await wait(300)

  await requests[1].respond(200, resultNamed('Newer'))
  await requests[0].respond(200, resultNamed('Older'))

  expect(screen.getByText('Newer')).toBeTruthy()
  expect(screen.queryByText('Older')).toBeNull()
})

test('an older response does not end the loading state of a newer request', async () => {
  render(<App />)
  type('alpha')
  await wait(300)

  await requests[0].respond(200, resultNamed('Older'))

  expect(screen.getByRole('status').textContent).toBe('Searching…')
  expect(screen.queryByText('Older')).toBeNull()
})

test('pages forward and returns to the first page when a filter changes', async () => {
  render(<App />)
  await requests[0].respond(200, resultNamed('First'))
  expect(button('Previous').disabled).toBe(true)

  fireEvent.click(button('Next'))
  expect(requests[1].params.get('page')).toBe('1')
  await requests[1].respond(200, resultNamed('Second', { page: 1 }))

  fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'TOOLS' } })
  expect(requests[2].params.get('category')).toBe('TOOLS')
  expect(requests[2].params.get('page')).toBe('0')
  await requests[2].respond(200, resultNamed('Tools'))

  fireEvent.click(button('Next'))
  await requests[3].respond(200, resultNamed('Tools 2', { page: 1 }))
  type('alpha')
  await wait(300)
  expect(requests[4].params.get('page')).toBe('0')
})

test('keeps focus on the paging button and ignores clicks while a page loads', async () => {
  render(<App />)
  await requests[0].respond(200, resultNamed('First'))

  button('Next').focus()
  fireEvent.click(button('Next'))
  fireEvent.click(button('Next'))

  expect(requests).toHaveLength(2)
  expect(button('Next').disabled).toBe(false)
  expect(document.activeElement).toBe(button('Next'))
})

test('says when nothing matches', async () => {
  render(<App />)
  await requests[0].respond(200, resultNamed('', { items: [], total: 0, totalPages: 0 }))

  expect(screen.getByRole('status').textContent).toContain('No products found')
  expect(screen.queryByRole('table')).toBeNull()
})

test('shows the reason a search was rejected', async () => {
  render(<App />)
  await requests[0].respond(400, { detail: 'q must be at most 80 characters' })

  expect(screen.getByRole('alert').textContent).toContain('q must be at most 80 characters')
})

test('shows a connection failure and recovers on retry', async () => {
  render(<App />)
  await requests[0].fail()
  expect(screen.getByRole('alert').textContent).toContain('Could not reach the server')

  fireEvent.click(button('Retry'))
  await requests[1].respond(200, resultNamed('Alpha Drill'))

  expect(screen.queryByRole('alert')).toBeNull()
  expect(screen.getByText('Alpha Drill')).toBeTruthy()
})

test('stops at the last page the API accepts', () => {
  const result = resultNamed('Item', { page: 1000, total: 45006, totalPages: 2251 })
  render(<SearchResults loading={false} result={result} onPageChange={() => {}} />)

  expect(button('Next').disabled).toBe(true)
  expect(screen.getByText('Narrow your search to see more products.')).toBeTruthy()
})
