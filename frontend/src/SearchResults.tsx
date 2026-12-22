import { MAX_PAGE, type SearchResult } from './api'

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

interface Props {
  loading: boolean
  result?: SearchResult
  onPageChange: (page: number) => void
}

function describe(loading: boolean, result?: SearchResult) {
  if (loading || !result) return 'Searching…'
  if (result.total === 0) return 'No products found. Try a different name or category.'
  return `${result.total.toLocaleString('en-US')} ${result.total === 1 ? 'product' : 'products'} found`
}

/** While loading, the previous results stay in place but dimmed, so the page does not jump. */
export function SearchResults({ loading, result, onPageChange }: Props) {
  return (
    <section aria-label="Search results" aria-busy={loading}>
      <p role="status">{describe(loading, result)}</p>

      {result && result.total > 0 && (
        <div className={loading ? 'opacity-50' : undefined}>
          <div className="table-responsive">
            <table className="table table-striped align-middle">
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Name</th>
                  <th scope="col">Category</th>
                  <th scope="col" className="text-end">
                    Price
                  </th>
                </tr>
              </thead>
              <tbody>
                {result.items.map((product) => (
                  <tr key={product.id}>
                    <td>{product.id}</td>
                    <td>{product.name}</td>
                    <td>{product.category}</td>
                    <td className="text-end">{usd.format(product.priceCents / 100)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination loading={loading} result={result} onPageChange={onPageChange} />
        </div>
      )}
    </section>
  )
}

function Pagination({ loading, result, onPageChange }: Props & { result: SearchResult }) {
  const { page, totalPages } = result
  const atPageLimit = page >= MAX_PAGE && page + 1 < totalPages

  // The disabled attribute would drop keyboard focus on every page load, so ignore clicks instead.
  function goTo(nextPage: number) {
    if (!loading) onPageChange(nextPage)
  }

  return (
    <nav aria-label="Result pages">
      <div className="d-flex justify-content-between align-items-center">
        <button
          type="button"
          className="btn btn-outline-primary"
          disabled={page === 0}
          aria-disabled={loading}
          onClick={() => goTo(page - 1)}
        >
          Previous
        </button>
        <span>
          Page {(page + 1).toLocaleString('en-US')} of {totalPages.toLocaleString('en-US')}
        </span>
        <button
          type="button"
          className="btn btn-outline-primary"
          disabled={page + 1 >= totalPages || atPageLimit}
          aria-disabled={loading}
          onClick={() => goTo(page + 1)}
        >
          Next
        </button>
      </div>
      {atPageLimit && <p className="text-body-secondary mt-2">Narrow your search to see more products.</p>}
    </nav>
  )
}
