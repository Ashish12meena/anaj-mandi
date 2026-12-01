import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import Decimal from 'decimal.js'
import { HandCoins } from 'lucide-react'
import { Button, buttonVariants } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { formatDate, formatRupees } from '@/utils/format'
import { TODAY } from '@/mocks/data'
import { useFarmers } from '@/mocks/farmerStore'
import { useClients } from '@/mocks/clientStore'
import { OPENING_REF, partyMoney, payBillPath, type PartyKind } from './partyMoney'

/** Bills older than this many days are marked, so the counter sees who has waited long. */
const LONG_WAIT_DAYS = 30

const daysBetween = (from: string, to: string) => Math.max(0, Math.round((Date.parse(to) - Date.parse(from)) / 86_400_000))

/**
 * "Waiting for payment" (owner review, 1 Dec 2026): every bill not yet fully paid, oldest first, with a Pay
 * button that opens the payment form for that bill. The cashier can work down the list without searching.
 * - `limit`: show only the first few (Dashboard) with a link to the full list.
 */
export function BillsAwaitingPayment({ kind, limit, id }: { kind: PartyKind; limit?: number; id?: string }) {
  const { t } = useTranslation()
  const cfg = partyMoney[kind]
  const farmers = useFarmers()
  const clients = useClients()
  const parties = kind === 'farmer' ? farmers : clients
  const [expanded, setExpanded] = useState(false)
  const { hash } = useLocation()
  useEffect(() => { if (id && hash === `#${id}`) document.getElementById(id)?.scrollIntoView({ block: 'start' }) }, [id, hash])

  const bills = useMemo(() => parties
    .flatMap((p) => cfg.openBills(p.id).map((b) => ({ ...b, party: p })))
    .sort((a, b) => a.date.localeCompare(b.date) || a.ref.localeCompare(b.ref)), [parties, cfg])
  if (bills.length === 0) return null

  const total = bills.reduce((s, b) => s.plus(b.outstanding), new Decimal(0))
  const shown = limit ? bills.slice(0, limit) : expanded ? bills : bills.slice(0, 10)
  const ns = `waiting.${kind}`

  return (
    <Panel id={id} className="scroll-mt-20">
      <PanelHeader
        title={t(`${ns}.title`)}
        description={t('waiting.summary', { count: bills.length, amount: formatRupees(total) })}
        actions={limit && bills.length > limit
          ? <Link to={`${cfg.basePath}#waiting`} className="text-sm font-medium text-primary hover:underline max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('waiting.seeAll', { count: bills.length })}</Link>
          : undefined}
      />
      <Table>
        <THead>
          <Tr>
            <Th>{t('waiting.columns.bill')}</Th>
            <Th>{t(`${ns}.party`)}</Th>
            <Th>{t('waiting.columns.date')}</Th>
            <Th>{t('waiting.columns.waiting')}</Th>
            <Th numeric>{t('waiting.columns.due')}</Th>
            <Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr>
        </THead>
        <TBody>
          {shown.map((b) => {
            const days = daysBetween(b.date, TODAY)
            return (
              <Tr key={b.id}>
                <Td primary className="whitespace-nowrap">
                  <Link to={b.to} className="font-medium text-primary hover:underline">{b.ref === OPENING_REF ? t('openingBalances.item') : b.ref}</Link>
                </Td>
                <Td primary><Link to={cfg.partyPath(b.party.id)} className="hover:underline">{b.party.name}</Link></Td>
                <Td className="whitespace-nowrap">{formatDate(b.date)}</Td>
                <Td className="whitespace-nowrap">
                  {days > LONG_WAIT_DAYS
                    ? <Badge tone="warning">{t('waiting.days', { count: days })}</Badge>
                    : <span className="text-ink-secondary">{days === 0 ? t('waiting.today') : t('waiting.days', { count: days })}</span>}
                </Td>
                <Td numeric className="font-semibold">{formatRupees(b.outstanding)}</Td>
                <Td actions className="w-px whitespace-nowrap text-right">
                  <Link to={payBillPath(kind, b.party.id, b.id, b.outstanding)} className={buttonVariants({ variant: 'secondary', size: 'sm' })}>
                    <HandCoins aria-hidden="true" />{t(`${ns}.pay`)}
                  </Link>
                </Td>
              </Tr>
            )
          })}
        </TBody>
      </Table>
      {!limit && bills.length > 10 && (
        <div className="border-t border-line px-4 py-3">
          <Button variant="ghost" size="sm" onClick={() => setExpanded((e) => !e)}>
            {expanded ? t('waiting.showFewer') : t('waiting.showAll', { count: bills.length })}
          </Button>
        </div>
      )}
    </Panel>
  )
}
