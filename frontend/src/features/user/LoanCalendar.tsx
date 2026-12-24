import { useState } from 'react'
import { formatDate, today } from '../../shared/loanDates'
import { Icon } from '../admin/Controls'
import './LoanCalendar.css'

export type BlockedPeriod = { startDate: string; endDate: string; overdue: boolean }
export type DateRange = { start: string; end: string }

const weekdays = ['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min']
const monthTitle = new Intl.DateTimeFormat('id-ID', { month: 'long', year: 'numeric', timeZone: 'UTC' })
const iso = (date: Date) => date.toISOString().slice(0, 10)

export default function LoanCalendar({ schedule, range, onChange, saving }: {
  schedule: BlockedPeriod[]
  range: DateRange
  onChange: (value: DateRange) => void
  saving: boolean
}) {
  const current = today()
  const { start, end } = range
  const [month, setMonth] = useState(() => (start || current).slice(0, 7))
  const [hover, setHover] = useState('')
  const [year, number] = month.split('-').map(Number)
  const first = new Date(Date.UTC(year, number - 1, 1))
  const offset = (first.getUTCDay() + 6) % 7
  const days = new Date(Date.UTC(year, number, 0)).getUTCDate()
  const choosingEnd = Boolean(start && !end)
  const nextBooking = choosingEnd ? schedule.find(p => p.startDate > start) : undefined

  function changeMonth(step: number) {
    setHover('')
    setMonth(iso(new Date(Date.UTC(year, number - 1 + step, 1))).slice(0, 7))
  }

  function choose(day: string) {
    setHover('')
    onChange(choosingEnd && day >= start ? { start, end: day } : { start: day, end: '' })
  }

  return (
    <section className="loan-calendar" aria-label="Periode peminjaman">
      <div className="calendar-selection" aria-live="polite">
        <div data-active={!start}><span>Tanggal pinjam</span>{start ? formatDate(start) : 'Pilih tanggal'}</div>
        <Icon name="next" />
        <div data-active={choosingEnd}><span>Rencana kembali</span>{end ? formatDate(end) : 'Pilih tanggal'}</div>
      </div>
      <div className="calendar-month">
        <button type="button" aria-label="Bulan sebelumnya" disabled={saving || month <= current.slice(0, 7)}
          onClick={() => changeMonth(-1)}><Icon name="back" /></button>
        <strong aria-live="polite">{monthTitle.format(first)}</strong>
        <button type="button" aria-label="Bulan berikutnya" disabled={saving || month === '9999-12'}
          onClick={() => changeMonth(1)}><Icon name="next" /></button>
      </div>
      <div className="calendar-days" onMouseLeave={() => setHover('')}>
        {weekdays.map(label => <span key={label}>{label}</span>)}
        {Array.from({ length: days }, (_, index) => {
          const day = month + '-' + String(index + 1).padStart(2, '0')
          const taken = schedule.some(p => p.startDate <= day && day <= p.endDate)
          const crosses = Boolean(nextBooking && day >= nextBooking.startDate)
          const disabled = saving || day < current || taken || crosses
          const edge = day === start || day === end
          const selected = edge || (day > start && day < end)
          const preview = choosingEnd && day > start && day <= hover && !disabled
          return (
            <button key={day} type="button" data-date={day} disabled={disabled}
              style={index === 0 ? { gridColumnStart: offset + 1 } : undefined}
              aria-label={formatDate(day) + (taken ? ', tidak tersedia' : '')}
              aria-current={day === current ? 'date' : undefined} aria-pressed={selected}
              data-taken={taken} data-edge={edge} data-preview={preview}
              onMouseEnter={() => setHover(disabled ? '' : day)}
              onClick={() => choose(day)}>
              {index + 1}
            </button>
          )
        })}
      </div>
      <div className="calendar-bottom">
        <span>{schedule.length ? <><s>12</s> Tidak tersedia</> : !start && 'Pilih tanggal pinjam dan kembali'}</span>
        <button type="button" disabled={!start || saving}
          onClick={() => { setHover(''); onChange({ start: '', end: '' }) }}>Pilih ulang</button>
      </div>
      {choosingEnd && (
        <p role="status">
          Pilih tanggal kembali{nextBooking && ` sebelum ${formatDate(nextBooking.startDate)}`}.
          Untuk satu hari, pilih tanggal yang sama.
        </p>
      )}
    </section>
  )
}
