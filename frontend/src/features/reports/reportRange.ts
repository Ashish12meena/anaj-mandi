import { useSearchParams } from 'react-router'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { businessToday } from '@/features/purchases/purchases'
import { GO_LIVE } from '@/mocks/finance'

/** Date range kept in the URL; default: go-live date (start of records) to today. */
export function useReportRange() {
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const today = businessToday()
  const start = (USE_BACKEND ? firm.goLiveDate : GO_LIVE) || today
  const from = params.get('from') || start
  const to = params.get('to') || today
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }
  return { from, to, today, set, params }
}
