import { useEffect, useState } from 'react'
import { searchProducts, type Search, type SearchResult } from './api'

interface Outcome {
  search: Search
  result?: SearchResult
  error?: string
}

/**
 * Sends a request whenever the search changes. Each outcome remembers which search it belongs to,
 * so we are still loading until the outcome for the current search arrives.
 */
export function useProductSearch(search: Search) {
  const [outcome, setOutcome] = useState<Outcome>()

  useEffect(() => {
    const controller = new AbortController()
    const finish = (next: Omit<Outcome, 'search'>) => {
      // A newer search has started, so ignore this one.
      if (!controller.signal.aborted) {
        setOutcome({ search, ...next })
      }
    }

    searchProducts(search, controller.signal).then(
      (result) => finish({ result }),
      (error: Error) => finish({ error: error.message }),
    )
    return () => controller.abort()
  }, [search])

  const loading = outcome?.search !== search
  return { loading, result: outcome?.result, error: loading ? undefined : outcome?.error }
}
