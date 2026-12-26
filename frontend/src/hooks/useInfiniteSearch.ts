import { keepPreviousData, useInfiniteQuery, type QueryKey } from '@tanstack/react-query'
import type { PageResponse } from '@/types/api'

export const SEARCH_PAGE_SIZE = 20

/**
 * Unified infinite-scroll search hook:
 * - Loads first 20 items, loads +20 on scroll
 * - Cancels superseded in-flight requests via AbortSignal
 * - Caches previously searched keywords (60s fresh / 5m GC) and keeps previous rows while fetching
 */
export function useInfiniteSearch<T>(opts: {
  queryKey: QueryKey
  queryFn: (ctx: { page: number; size: number; signal: AbortSignal }) => Promise<PageResponse<T>>
  enabled?: boolean
}) {
  const query = useInfiniteQuery({
    queryKey: opts.queryKey,
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      opts.queryFn({ page: pageParam, size: SEARCH_PAGE_SIZE, signal }),
    getNextPageParam: (lastPage) =>
      lastPage.page + 1 >= lastPage.totalPages
        ? undefined
        : lastPage.page + 1,
    placeholderData: keepPreviousData,
    staleTime: 60_000,
    gcTime: 5 * 60_000,
    enabled: opts.enabled,
  })

  const items = query.data?.pages.flatMap((p) => p.items) ?? []
  const totalElements = query.data?.pages[0]?.totalElements ?? items.length

  return {
    ...query,
    items,
    totalElements,
  }
}
