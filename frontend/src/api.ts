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

/** The API does not go past page 1000, even if there are more results. */
export const MAX_PAGE = 1000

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
    throw new Error('Could not reach the server. Check your connection and try again.')
  }

  // If the API is down, the reply may not be JSON.
  const body = await response.json().catch(() => null)
  if (!response.ok || body === null) {
    throw new Error(body?.detail ?? 'Something went wrong while searching. Please try again.')
  }
  return body
}
