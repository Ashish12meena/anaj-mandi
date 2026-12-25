import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2, MapPin, Phone, type LucideIcon } from 'lucide-react'
import type { UseQueryResult } from '@tanstack/react-query'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile } from '@/utils/mobile'
import type { Party } from './parties'

/**
 * The farmer or client page before the record is there: loading, "does not exist in this firm"
 * (another firm's id, the other kind's id or a malformed one), or a failed call with "Try again".
 */
export function PartyQueryState({ query, title, notFound, backTo, icon, children }: {
  query: UseQueryResult<Party>
  title: string
  notFound: string
  backTo: string
  icon: LucideIcon
  children: (party: Party) => ReactNode
}) {
  const { t } = useTranslation()
  if (query.isPending) {
    return (
      <div className="flex justify-center py-16" role="status">
        <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
      </div>
    )
  }
  if (query.isError) {
    const missing = ['PARTY_NOT_FOUND', 'BAD_REQUEST'].includes(errorCode(query.error) ?? '')
    return (
      <div className="space-y-6">
        <PageHeader title={title} />
        <Panel>
          {missing ? (
            <EmptyState icon={icon} message={notFound}
              action={<ActionLink to={backTo} className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</ActionLink>} />
          ) : (
            <div className="space-y-3 px-5 py-6">
              <p className="text-sm text-danger" role="alert">{errorText(t, query.error)}</p>
              <Button variant="secondary" size="sm" onClick={() => void query.refetch()}>{t('mandis.retry')}</Button>
            </div>
          )}
        </Panel>
      </div>
    )
  }
  return <>{children(query.data)}</>
}

/** Under the page title: deactivated badge, place and mobile. */
export function PartyHeaderContext({ party }: { party: Party }) {
  const { t } = useTranslation()
  return (
    <span className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-ink-secondary">
      {!party.isActive && <Badge tone="neutral">{t('parties.deactivated')}</Badge>}
      {party.village && <span className="inline-flex items-center gap-1.5"><MapPin className="size-4" aria-hidden="true" />{party.village}</span>}
      {party.mobile && <span className="tabular inline-flex items-center gap-1.5"><Phone className="size-4" aria-hidden="true" />{displayMobile(party.mobile)}</span>}
    </span>
  )
}

/** "Deactivated: ..." under the header of a deactivated farmer or client. */
export function PartyDeactivatedNote({ text }: { text: string }) {
  return <p role="status" className="rounded-lg border border-line bg-surface-muted px-5 py-3 text-sm text-ink-secondary">{text}</p>
}

/** Every contact detail, with "Deactivate" in the panel header while the record is active and the person may do it. */
export function PartyContactPanel({ party, villageLabel, onDeactivate }: { party: Party; villageLabel: string; onDeactivate?: () => void }) {
  const { t } = useTranslation()
  return (
    <Panel>
      <PanelHeader title={t('parties.contact')}
        actions={party.isActive && onDeactivate && <Button size="sm" variant="ghost" onClick={onDeactivate}>{t('parties.deactivate')}</Button>} />
      <PanelBody className="grid gap-3 text-sm sm:grid-cols-3">
        <Detail label={t('parties.form.name')} value={party.name} />
        <Detail label={villageLabel} value={party.village} />
        <Detail label={t('parties.form.mobile')} value={party.mobile && displayMobile(party.mobile)} />
        <Detail label={t('parties.form.district')} value={party.district} />
        <Detail label={t('parties.form.state')} value={party.state} />
        <Detail label={t('parties.form.email')} value={party.email} />
        <Detail label={t('parties.form.address')} value={party.address} className="sm:col-span-3" />
        {party.notes && <Detail label={t('parties.form.notes')} value={party.notes} className="whitespace-pre-line sm:col-span-3" />}
      </PanelBody>
    </Panel>
  )
}

function Detail({ label, value, className }: { label: string; value: string; className?: string }) {
  return <span className={className}><span className="block text-xs text-ink-secondary">{label}</span>{value || '–'}</span>
}
