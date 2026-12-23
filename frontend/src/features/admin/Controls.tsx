import type { ReactNode } from 'react'
import type { TableControls } from './useTableControls'

const icons = {
  calendar: 'M4 5h16v16H4zM8 3v4m8-4v4M4 10h16M8 14h2m4 0h2m-8 3h2',
  menu: 'M3 6h18M3 12h18M3 18h18',
  plus: 'M12 4v16M4 12h16',
  pencil: 'M15 5l4 4M4 16L17 3a2 2 0 0 1 3 0l1 1a2 2 0 0 1 0 3L8 20l-5 1z',
  trash: 'M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7',
  down: 'M6 9l6 6 6-6',
  sort: 'M7 9l5-5 5 5M7 15l5 5 5-5',
  assets: 'M3 7l9-5 9 5v10l-9 5-9-5zM3 7l9 5 9-5M12 12v10M7.5 4.5l9 5',
  loans: 'M9 5H5v16h14V5h-4M9 3h6v4H9zM8 12h8M8 16h5',
  folder: 'M3 6a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM3 10h18',
  history: 'M3 11a9 9 0 1 1 2.6 7.4M3 5v6h6M12 7v5l3 2',
  eye: 'M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
  logout: 'M10 4H4v16h6M9 12h12m-5-5 5 5-5 5',
  next: 'M9 6l6 6-6 6',
  back: 'M15 6l-6 6 6 6',
  close: 'M6 6l12 12M18 6 6 18',
}

export function Icon({ name }: { name: keyof typeof icons }) {
  return (
    <svg aria-hidden="true" viewBox="0 0 24 24" width="18" height="18" stroke="currentColor"
      fill="none" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
      <path d={icons[name]} />
    </svg>
  )
}

export function TableToolbar({ controls, unit, searchLabel, children }: {
  controls: TableControls; unit: string; searchLabel: string; children?: ReactNode
}) {
  return (
    <div className="table-toolbar">
      <label>
        <span>Menampilkan</span>
        <select aria-label={`Jumlah ${unit} per halaman`} value={controls.limit}
          onChange={event => controls.changeLimit(Number(event.target.value))}>
          {[5, 10, 25, 50, 100].map(n => <option key={n}>{n}</option>)}
        </select>
        <span>{unit}</span>
      </label>
      {children}
      <label className="admin-search">
        Cari:
        <input type="search" aria-label={searchLabel} value={controls.search} maxLength={255}
          onChange={event => controls.changeSearch(event.target.value)} />
      </label>
    </div>
  )
}

function pageNumbers(page: number, pages: number) {
  if (pages <= 3) return Array.from({ length: pages }, (_, index) => index + 1)
  if (page <= 2) return [1, 2, null, pages]
  if (page >= pages - 1) return [1, null, pages - 1, pages]
  return [1, null, page, null, pages]
}

type Column = string | { title: string; order?: 'ascending' | 'descending'; onSort: () => void }

export function DataTable<T extends { id: number } | { assetCode: string }>({ label, columns, rows, total, renderRow, controls, empty, loading, error, retry }: {
  label: string; columns: Column[]; rows: T[]; total: number; controls: TableControls; empty: string
  loading: boolean; error: string; retry: () => void
  renderRow: (row: T, number: number) => ReactNode
}) {
  const { page, limit, setPage } = controls
  const pages = Math.ceil(total / limit)
  const start = (page - 1) * limit
  const first = rows.length ? start + 1 : 0
  const last = rows.length ? start + rows.length : 0
  if (error) return (
    <div className="list-state" role="alert">
      {error}
      <button onClick={retry}>Coba lagi</button>
    </div>
  )
  return (
    <>
      {loading ? (
        <p className="list-state" role="status">Memuat data…</p>
      ) : rows.length === 0 ? (
        <div className="list-state" role="status"><Icon name="folder" />{empty}</div>
      ) : (
        <div className="admin-scroll" key={page}>
          <table aria-label={label}>
            <thead><tr>{columns.map(column => typeof column === 'string'
              ? <th key={column} scope="col">{column}</th>
              : <th key={column.title} scope="col" aria-sort={column.order}>
                  <button className="sort-column" onClick={column.onSort}>
                    {column.title}<Icon name={column.order ? 'down' : 'sort'} />
                  </button>
                </th>
            )}</tr></thead>
            <tbody>{rows.map((row, index) =>
              <tr key={'id' in row ? row.id : row.assetCode}>{renderRow(row, start + index + 1)}</tr>
            )}</tbody>
          </table>
        </div>
      )}
      <div className="admin-pager" aria-busy={loading}>
        <span className="page-info">Menampilkan {first} ke {last} dari {total} entri</span>
        <span className="page-range" title={`Menampilkan ${first} ke ${last} dari ${total} entri`}>
          {first}–{last} / {total}
        </span>
        <nav aria-label={`Halaman ${label.toLowerCase()}`}>
          <button aria-label="Sebelumnya" disabled={loading || page <= 1} onClick={() => setPage(page - 1)}><Icon name="back" /></button>
          {pageNumbers(page, pages).map((number, index) => number === null
            ? <span key={`gap-${index}`} aria-hidden="true">…</span>
            : <button key={number} disabled={loading} aria-label={`Halaman ${number}`}
                aria-current={number === page ? 'page' : undefined}
                onClick={() => setPage(number)}>{number}</button>
          )}
          <button aria-label="Berikutnya" disabled={loading || page >= pages} onClick={() => setPage(page + 1)}><Icon name="next" /></button>
        </nav>
      </div>
    </>
  )
}
