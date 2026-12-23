import { useEffect, useState, type SubmitEvent } from 'react'
import { CATEGORIES, type Search } from './api'
import { SearchResults } from './SearchResults'
import { useProductSearch } from './useProductSearch'

const DEBOUNCE_MS = 300

/** A changed filter starts again from the first page. If nothing changed, we return the same object and skip the request. */
function withFilters(search: Search, filters: Partial<Omit<Search, 'page'>>): Search {
  const next = { ...search, ...filters, page: 0 }
  return next.query === search.query && next.category === search.category ? search : next
}

export function App() {
  const [input, setInput] = useState('')
  const [search, setSearch] = useState<Search>({ query: '', category: '', page: 0 })
  const { loading, result, error } = useProductSearch(search)
  const query = input.trim()

  useEffect(() => {
    const timer = setTimeout(() => setSearch((current) => withFilters(current, { query })), DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [query])

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    setSearch((current) => withFilters(current, { query }))
  }

  return (
    <main className="container py-4">
      <h1 className="h3 mb-4">Product search</h1>

      <form role="search" className="row g-3 mb-4" onSubmit={handleSubmit}>
        <div className="col-sm-8">
          <label htmlFor="query" className="form-label">
            Product name starts with
          </label>
          <input
            id="query"
            type="search"
            className="form-control"
            autoComplete="off"
            value={input}
            onChange={(event) => setInput(event.target.value)}
          />
        </div>
        <div className="col-sm-4">
          <label htmlFor="category" className="form-label">
            Category
          </label>
          <select
            id="category"
            className="form-select"
            value={search.category}
            onChange={(event) => {
              const category = event.target.value as Search['category']
              setSearch((current) => withFilters(current, { query, category }))
            }}
          >
            <option value="">All categories</option>
            {CATEGORIES.map((category) => (
              <option key={category} value={category}>
                {category}
              </option>
            ))}
          </select>
        </div>
      </form>

      {error ? (
        <div role="alert" className="alert alert-danger d-flex justify-content-between align-items-center">
          {error}
          <button
            type="button"
            className="btn btn-outline-danger btn-sm ms-3"
            onClick={() => setSearch((current) => ({ ...current }))}
          >
            Retry
          </button>
        </div>
      ) : (
        <SearchResults
          loading={loading}
          result={result}
          onPageChange={(page) => setSearch((current) => ({ ...current, page }))}
        />
      )}
    </main>
  )
}
