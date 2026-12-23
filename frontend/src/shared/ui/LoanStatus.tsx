import type { Loan } from '../../features/admin/types'
import { loanStage, loanStatuses } from '../loanStatus'
import { today } from '../loanDates'

export default function LoanStatus({ loan }: { loan: Loan }) {
  const stage = loanStage(loan)
  return (
    <>
      <span className={'badge ' + stage}>{loanStatuses[stage]}</span>
      {stage === 'BORROWED' && loan.endDate < today() && <small className="overdue">Terlambat</small>}
    </>
  )
}
