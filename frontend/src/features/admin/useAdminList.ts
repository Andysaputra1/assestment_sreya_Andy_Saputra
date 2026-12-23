import { useEffect, useState } from 'react'
import type { Auth } from '../auth/useAuth'
import type { TableControls } from './useTableControls'

export type ListProps = {
  scope?: 'admin' | 'user'
  get: Auth['get']
  revision: number
  retry: () => void
}

type Page<T> = { data: T[]; total: number; limit: number; offset: number }

export function useAdminData<T>({ get, revision, scope = 'admin' }: ListProps, path: string | null, refresh = 0) {
  const [result, setResult] = useState<{ path: string; revision: number; data?: T; error: string }>()

  useEffect(() => {
    if (!path) return
    const controller = new AbortController()
    const { signal } = controller

    get<T>('/' + scope + '/' + path, signal).then(data => {
      if (!signal.aborted) setResult({ path, revision, data, error: '' })
    }).catch(reason => {
      if (!signal.aborted) {
        const error = reason instanceof Error ? reason.message : 'Data gagal dimuat.'
        setResult({ path, revision, error })
      }
    })
    return () => controller.abort()
  }, [get, revision, path, refresh, scope])

  if (!result || result.revision !== revision || result.path !== path) {
    return { data: undefined, previous: result?.data, loading: Boolean(path), error: '' }
  }
  return { ...result, previous: undefined, loading: false }
}

export function useAdminList<T>(props: ListProps, path: string, table: TableControls,
  filters: Record<string, string | undefined> = {}) {
  const { limit, page, query, setPage } = table
  const offset = (page - 1) * limit
  const params = new URLSearchParams({ limit: String(limit), offset: String(offset) })
  if (query) params.set('search', query)
  for (const [key, value] of Object.entries(filters)) {
    if (value) params.set(key, value)
  }
  const [refresh, setRefresh] = useState(0)
  const { data, previous, loading, error } = useAdminData<Page<T>>(props, path + '?' + params, refresh)

  // A refresh may remove the last row on the current page.
  useEffect(() => {
    if (data && offset > 0 && offset >= data.total) {
      setPage(Math.max(1, Math.ceil(data.total / limit)))
    }
  }, [data, offset, limit, setPage])

  // Keep the pager in place while the next page loads, without showing old rows.
  return {
    rows: data?.data ?? [], total: data?.total ?? previous?.total ?? 0, loading, error,
    reload: () => setRefresh(value => value + 1),
  }
}
