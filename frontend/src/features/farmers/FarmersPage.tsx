import { useMemo, useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Plus, Search, Tractor } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { formatDate } from '@/utils/format'
import { BalanceCell } from '@/features/parties/PartyBalance'
import { useFarmers } from '@/mocks/farmerStore'
import { AddFarmerDialog } from './components/AddFarmerDialog'

/**
 * Guideline 8.5: search by name / mobile / village; the balance column always says WHICH
 * way it runs - the firm owes the farmer, or the farmer holds an advance (PRD 12.1).
 */
export function FarmersPage() {
  const { t } = useTranslation()
  const farmers = useFarmers()
  const [query, setQuery] = useState('')
  const [adding, setAdding] = useState(false)

  const rows = useMemo(() => {
    const q = query.trim().toLowerCase().replace(/\s/g, '')
    if (!q) return farmers
    return farmers.filter((f) => [f.name, f.village, f.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q)))
  }, [farmers, query])

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('farmers.title')}
        description={t('farmers.description')}
        actions={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('farmers.new')}</Button>}
      />

      <Panel>
        <div className="border-b border-line p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
            <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t('farmers.search')} aria-label={t('farmers.search')} className="pl-9" />
          </div>
        </div>

        {rows.length === 0 ? (
          <EmptyState icon={Tractor} message={t('farmers.noResults')}
            action={<Button variant="secondary" onClick={() => setQuery('')}>{t('common.clearFilters')}</Button>} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('farmers.columns.farmer')}</Th>
                <Th>{t('farmers.columns.village')}</Th>
                <Th>{t('farmers.columns.mobile')}</Th>
                <Th numeric>{t('farmers.columns.balance')}</Th>
                <Th>{t('farmers.columns.lastActivity')}</Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((f) => <FarmerRow key={f.id} farmer={f} />)}
            </TBody>
          </Table>
        )}
      </Panel>

      <AddFarmerDialog open={adding} onOpenChange={setAdding} />
    </div>
  )
}

function FarmerRow({ farmer }: { farmer: ReturnType<typeof useFarmers>[number] }) {
  const { t } = useTranslation()
  return (
    <Tr>
      <Td primary className="font-medium"><Link to={`/farmers/${farmer.id}`} className="text-primary hover:underline">{farmer.name}</Link></Td>
      <Td primary>{farmer.village}</Td>
      <Td className="tabular whitespace-nowrap">{farmer.mobile}</Td>
      <Td numeric><BalanceCell value={farmer.balance} words={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }} /></Td>
      <Td className="whitespace-nowrap">{formatDate(farmer.lastActivity)}</Td>
    </Tr>
  )
}
