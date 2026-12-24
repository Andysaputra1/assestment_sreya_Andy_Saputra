import { useRef, useState } from 'react'
import { formatDate, today } from '../../shared/loanDates'
import { Icon } from '../admin/Controls'
import LoanCalendar, { type DateRange } from './LoanCalendar'

export default function PeriodFilter({ value, onChange }: {
  value?: DateRange
  onChange: (range?: DateRange) => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [draft, setDraft] = useState<DateRange>()
  const label = value && (value.start === value.end
    ? formatDate(value.start)
    : formatDate(value.start) + ' – ' + formatDate(value.end))

  function open() {
    setDraft(value ?? { start: '', end: '' })
    dialog.current?.showModal()
  }

  return (
    <div className="period-filter">
      <button className="period-trigger" aria-haspopup="dialog" onClick={open}>
        <Icon name="calendar" />{label ?? 'Periode pinjam'}
      </button>
      {value && <button className="text-action" aria-label="Hapus filter periode" onClick={() => onChange()}>
        <Icon name="close" />
      </button>}
      <dialog ref={dialog} className="add-dialog loan-request" aria-labelledby="period-title"
        onClose={() => setDraft(undefined)}>
        <div className="section-title">
          <h2 id="period-title">Periode pinjam</h2>
          <button className="text-action" aria-label="Tutup" onClick={() => dialog.current?.close()}>
            <Icon name="close" />
          </button>
        </div>
        {draft && <form onSubmit={event => {
          event.preventDefault()
          if (draft.start < today() || draft.end < draft.start) return
          dialog.current?.close()
          onChange(draft)
        }}>
          <LoanCalendar schedule={[]} range={draft} onChange={setDraft} saving={false} />
          <div className="add-actions">
            <button type="button" onClick={() => dialog.current?.close()}>Batal</button>
            <button type="submit" disabled={!draft.start || !draft.end}>Terapkan</button>
          </div>
        </form>}
      </dialog>
    </div>
  )
}
