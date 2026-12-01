import { useSearchParams } from 'react-router'
import { TODAY } from '@/mocks/data'
import { GO_LIVE } from '@/mocks/finance'

/** Date range kept in the URL; default: go-live date (start of records) to today. */
export function useReportRange() {
  const [params, setParams] = useSearchParams()
  const from = params.get('from') || GO_LIVE
  const to = params.get('to') || TODAY
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }
  return { from, to, set, params }
}
