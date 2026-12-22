import { useEffect, useState } from 'react'
import { searchProducts, type Search, type SearchResult } from './api'

interface Outcome {
  search: Search
  result?: SearchResult
  error?: string
}

/**
 * Runs a request for each new search object. Loading means "the latest outcome belongs to an older
 * search", so a late response can never be mistaken for the current one.
 */
export function useProductSearch(search: Search) {
  const [outcome, setOutcome] = useState<Outcome>()

  useEffect(() => {
    const controller = new AbortController()
    const finish = (next: Omit<Outcome, 'search'>) => {
      // Checked as well as aborting, because a response may already be on its way back.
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
