import { useEffect, useState } from 'react'

export function useTableControls(initialSearch = '') {
  const [search, setSearch] = useState(initialSearch)
  const [query, setQuery] = useState(initialSearch.trim())
  const [page, setPage] = useState(1)
  const [limit, setLimit] = useState(10)

  useEffect(() => {
    const value = search.trim()
    if (value === query) return
    const timer = setTimeout(() => {
      setQuery(value)
      setPage(1)
    }, 400)
    return () => clearTimeout(timer)
  }, [search, query])

  return {
    search, query, page, limit, setPage,
    changeSearch(value: string) {
      setSearch(value)
      if (!value.trim()) { setQuery(''); setPage(1) }
    },
    changeLimit(value: number) { setLimit(value); setPage(1) },
  }
}

export type TableControls = ReturnType<typeof useTableControls>

export function useTableSort({ setPage }: TableControls, initialSort = 'name') {
  const [sort, setSort] = useState(initialSort)
  const [direction, setDirection] = useState<'asc' | 'desc'>('asc')

  function sortable(field: string, title: string) {
    const order = direction === 'asc' ? 'ascending' : 'descending'
    return {
      title,
      order: sort === field ? order : undefined,
      onSort() {
        setDirection(sort === field && direction === 'asc' ? 'desc' : 'asc')
        setSort(field)
        setPage(1)
      },
    } as const
  }

  function resetSort() {
    setSort(initialSort)
    setDirection('asc')
    setPage(1)
  }

  return { sort, direction, sortable, resetSort }
}
