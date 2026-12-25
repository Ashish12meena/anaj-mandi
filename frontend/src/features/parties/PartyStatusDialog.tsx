import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { errorText } from '@/services/api/errorText'
import { formatRupees } from '@/utils/format'
import type { Party, PartyApi, PartyKind } from './parties'

/** Wording per kind: `farmerDetail.*` / `clientDetail.*` for the dialog, `farmers.*` / `clients.*` for balance words. */
const KEYS: Record<PartyKind, { detail: string; list: string }> = {
  farmer: { detail: 'farmerDetail', list: 'farmers' },
  client: { detail: 'clientDetail', list: 'clients' },
}

/**
 * Deactivate (PRD 7.5: hidden from the pickers, history kept) or reactivate a farmer or client,
 * after a confirmation. Refused while there is a balance either way (PARTY_HAS_BALANCE); the
 * dialog says so before asking, from the balance it already has.
 */
export function PartyStatusDialog({ kind, api, firmId, party, open, onOpenChange }: {
  kind: PartyKind
  api: PartyApi
  firmId: string
  party: Party
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const { t } = useTranslation()
  const { detail, list } = KEYS[kind]
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const action = party.isActive ? 'deactivate' : 'reactivate'
  const close = () => { setError(undefined); onOpenChange(false) }
  const owed = party.isActive && party.balance && !party.balance.isZero() ? party.balance : null

  const confirm = async () => {
    if (saving) return
    setSaving(true)
    setError(undefined)
    try {
      await (party.isActive ? api.deactivate(firmId, party.id) : api.reactivate(firmId, party.id))
      toast.success(t(`parties.done.${action}`, { name: party.name }))
      close()
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()}
      title={t(`parties.confirm.${action}Title`, { name: party.name })}
      description={owed
        ? t('parties.confirm.blocked', {
          name: party.name,
          balance: formatRupees(owed.abs()),
          way: owed.gt(0) ? t(`${list}.owes`) : t(`${list}.advance`),
        })
        : t(`${detail}.confirm.${action}`, { name: party.name })}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{owed ? t('common.close') : t('common.cancel')}</Button>
          {!owed && (
            <Button variant={action === 'deactivate' ? 'destructive' : 'primary'} loading={saving} onClick={() => void confirm()}>
              {t(`parties.${action}`)}
            </Button>
          )}
        </>
      }>
      {error && <p className="text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
