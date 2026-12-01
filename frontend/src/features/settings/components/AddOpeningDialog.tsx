import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { formatDate } from '@/utils/format'
import { crops, firms, godowns, moneyAccounts } from '@/mocks/data'
import { EXPENSE_CATEGORIES } from '@/mocks/money'
import { FarmerPicker } from '@/features/farmers/components/FarmerPicker'
import { ClientPicker } from '@/features/clients/components/ClientPicker'
import { isAmount } from '@/features/payments/allocation'

export type OpeningSection = 'accounts' | 'farmers' | 'clients' | 'stock' | 'expenses'
const QTY = /^\d+(\.\d{1,3})?$/

/** One dialog for every opening-balance section (PRD 16.2); the entry is dated on the go-live date. */
export function AddOpeningDialog({ section, onClose }: { section: OpeningSection | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const blank = { accountId: 'a1', partyId: '', direction: 'owes', amount: '', note: '', godownId: 'g1', cropId: 'c1', kg: '', bags: '', cost: '', estimated: false, category: 'bags', payee: '' }
  const [v, setV] = useState(blank)
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const isParty = section === 'farmers' || section === 'clients'
  const errors: Record<string, string | undefined> = section === 'stock'
    ? { kg: !QTY.test(v.kg.trim()) || Number(v.kg) <= 0 ? t('stock.invalidQty') : undefined, cost: !isAmount(v.cost) ? t('opening.costRequired') : undefined }
    : { amount: !isAmount(v.amount) ? t('money.amountInvalid') : undefined, partyId: isParty && !v.partyId ? t('money.required') : undefined }
  const ns = section === 'farmers' ? 'farmers' : 'clients'

  return (
    <Dialog
      open={section !== null}
      onOpenChange={(o) => !o && onClose()}
      title={section ? t(`opening.add.${section}`) : ''}
      description={t('opening.dated', { date: formatDate(firms[0].goLiveDate) })}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (Object.values(errors).some(Boolean)) return; onClose(); toast(t('common.notSaved')) }}>{t('opening.save')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        {section === 'accounts' && (
          <Field label={t('opening.columns.account')} required className="sm:col-span-2">
            <Select value={v.accountId} onChange={set('accountId')}>{moneyAccounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
          </Field>
        )}
        {isParty && (
          <>
            <Field label={t(section === 'farmers' ? 'opening.columns.farmer' : 'opening.columns.client')} required error={tried ? errors.partyId : undefined} className="sm:col-span-2">
              {section === 'farmers'
                ? <FarmerPicker value={v.partyId} onChange={(id) => setV((s) => ({ ...s, partyId: id }))} />
                : <ClientPicker value={v.partyId} onChange={(id) => setV((s) => ({ ...s, partyId: id }))} />}
            </Field>
            <Field label={t('opening.columns.direction')} required>
              <Select value={v.direction} onChange={set('direction')}>
                <option value="owes">{t(`${ns}.owes`)}</option>
                <option value="advance">{t(`${ns}.advance`)}</option>
              </Select>
            </Field>
          </>
        )}
        {section === 'expenses' && (
          <>
            <Field label={t('expenses.category')} required>
              <Select value={v.category} onChange={set('category')}>{EXPENSE_CATEGORIES.map((c) => <option key={c} value={c}>{t(`expenseCategory.${c}`)}</option>)}</Select>
            </Field>
            <Field label={t('expenses.payee')}><Input value={v.payee} onChange={set('payee')} /></Field>
          </>
        )}
        {section !== 'stock' && section && (
          <Field label={t('opening.columns.amount')} required error={tried ? errors.amount : undefined}>
            <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
          </Field>
        )}
        {section === 'stock' && (
          <>
            <Field label={t('stock.columns.godown')} required>
              <Select value={v.godownId} onChange={set('godownId')}>{godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}</Select>
            </Field>
            <Field label={t('stock.columns.crop')} required>
              <Select value={v.cropId} onChange={set('cropId')}>{crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}</Select>
            </Field>
            <Field label={t('stock.quantity')} required error={tried ? errors.kg : undefined}><Input inputMode="decimal" unit={t('common.kg')} value={v.kg} onChange={set('kg')} /></Field>
            <Field label={t('opening.bags')}><Input inputMode="numeric" unit={t('common.bags')} value={v.bags} onChange={set('bags')} /></Field>
            <Field label={t('stock.columns.avgCost')} required error={tried ? errors.cost : undefined} helper={t('opening.costHelper')}>
              <Input inputMode="decimal" unit="₹" value={v.cost} onChange={set('cost')} />
            </Field>
            <label className="flex items-center gap-2 self-end pb-2 text-sm">
              <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={v.estimated} onChange={(e) => setV((s) => ({ ...s, estimated: e.target.checked }))} />
              {t('opening.estimatedCheck')}
            </label>
          </>
        )}
        {section !== 'stock' && <Field label={t('opening.columns.note')} className={section === 'accounts' ? undefined : 'sm:col-span-2'}><Input value={v.note} onChange={set('note')} /></Field>}
      </div>
    </Dialog>
  )
}
