export const CATEGORIES = ['TOOLS', 'OFFICE', 'ELECTRONICS'] as const

export type Category = (typeof CATEGORIES)[number]

export interface Product {
  id: string
  name: string
  category: Category
  priceCents: number
}

export interface SearchResult {
  items: Product[]
  page: number
  size: number
  total: number
  totalPages: number
}

export interface Search {
  query: string
  category: Category | ''
  page: number
}

export const PAGE_SIZE = 20

/** The API accepts pages 0 to 1000, even when there are more results than that. */
export const MAX_PAGE = 1000

/** An error whose message can be shown to the user. */
export class SearchError extends Error {}

export async function searchProducts(search: Search, signal: AbortSignal): Promise<SearchResult> {
  const params = new URLSearchParams({
    q: search.query,
    category: search.category,
    page: String(search.page),
    size: String(PAGE_SIZE),
  })

  let response: Response
  try {
    response = await fetch(`/api/products/search?${params}`, { signal })
  } catch {
    throw new SearchError('Could not reach the server. Check your connection and try again.')
  }

  // A proxy can answer with something other than JSON, so do not assume the body parses.
  const body = await response.json().catch(() => null)
  if (!response.ok || body === null) {
    throw new SearchError(body?.detail ?? 'Something went wrong while searching. Please try again.')
  }
  return body
}
