// Times the search API. Start the API first, then run: node benchmark/benchmark.mjs
import assert from 'node:assert/strict'
import { execSync } from 'node:child_process'
import os from 'node:os'

const API = 'http://localhost:8080/api/products/search'
const RUNS = 3
const WARM_UPS = 5
const REQUESTS = 60

// The total and rows are what the API must return. A wrong reply stops the benchmark.
const CASES = [
  { name: 'item', params: 'q=item&page=0&size=20', total: 45_000, rows: 20 },
  { name: 'item + TOOLS', params: 'q=item&category=TOOLS&page=0&size=20', total: 15_000, rows: 20 },
  { name: 'all, first page', params: 'page=0&size=100', total: 45_006, rows: 100 },
  { name: 'all, page 450', params: 'page=450&size=100', total: 45_006, rows: 6 },
  { name: 'all, page 1000', params: 'page=1000&size=100', total: 45_006, rows: 0 },
]

/** Sends one search, checks the reply and returns how many milliseconds it took. */
async function timeSearch({ params, total, rows }) {
  const start = performance.now()
  const response = await fetch(`${API}?${params}`)
  const body = await response.json()
  const time = performance.now() - start

  assert.equal(response.status, 200)
  assert.equal(body.total, total)
  assert.equal(body.items.length, rows)
  return time
}

/** For example, 95% of the requests were at least as fast as percentile(times, 95). */
function percentile(sortedTimes, percent) {
  return sortedTimes[Math.ceil((sortedTimes.length * percent) / 100) - 1]
}

console.log(`CPU: ${os.cpus()[0].model.trim()}`)
console.log(`RAM: ${Math.round(os.totalmem() / 1024 ** 3)} GB`)
console.log(`Node: ${process.version}`)
console.log(`Commit: ${execSync('git rev-parse --short HEAD').toString().trim()}\n`)
console.log('| Run | Search | Total | Rows | p50 (ms) | p95 (ms) | Max (ms) |')
console.log('| --- | --- | --- | --- | --- | --- | --- |')

for (let run = 1; run <= RUNS; run++) {
  for (const search of CASES) {
    for (let i = 0; i < WARM_UPS; i++) await timeSearch(search)

    const times = []
    for (let i = 0; i < REQUESTS; i++) times.push(await timeSearch(search))
    times.sort((a, b) => a - b)

    const results = [percentile(times, 50), percentile(times, 95), times.at(-1)].map((time) => time.toFixed(1))
    console.log(`| ${[run, search.name, search.total, search.rows, ...results].join(' | ')} |`)
  }
}
