import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import type { ChargeTreatment } from '../calculation/purchaseCalculation'

const CATEGORIES = ['labour', 'transport', 'loading', 'mandi_fee', 'weighment', 'bags', 'rent', 'salary', 'electricity', 'misc'] as const

/**
 * PRD 9.5: a one-off line for this purchase only; the settings are not changed. A line paid by
 * the firm needs an expense category, like a configured "paid by firm" charge (PRD 5.4).
 */
export function OneOffChargeDialog({ open, onOpenChange, onAdd, sale, categories }: {
  open: boolean
  /** The firm's expense categories; the chosen one's id is passed on. Left out: the category keys. */
  categories?: { id: string; systemKey: string | null; name: string }[]
  /** Sale lines: deducted from the client bill, paid by the firm or paid by another party (PRD 14.3). */
  sale?: boolean
  onOpenChange: (open: boolean) => void
  onAdd: (name: string, amount: string, treatment: ChargeTreatment, expenseCategory?: string) => void
}) {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [amount, setAmount] = useState('')
  const first: ChargeTreatment = sale ? 'deduct_from_invoice' : 'deduct_from_farmer'
  const [treatment, setTreatment] = useState<ChargeTreatment>(first)
  const options = categories?.map((c) => ({ value: c.id, key: c.systemKey, name: c.name }))
    ?? CATEGORIES.map((k) => ({ value: k as string, key: k as string | null, name: k as string }))
  const firstCategory = options.find((o) => o.key === 'misc')?.value ?? options[0]?.value ?? ''
  const [category, setCategory] = useState(firstCategory)
  const [tried, setTried] = useState(false)
  const amountValid = /^\d+(\.\d{1,2})?$/.test(amount.trim()) && Number(amount) > 0
  const close = () => { setName(''); setAmount(''); setTreatment(first); setCategory(firstCategory); setTried(false); onOpenChange(false) }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t(sale ? 'oneOff.titleSale' : 'oneOff.title')}
      description={t(sale ? 'oneOff.helperSale' : 'oneOff.helper')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => {
            setTried(true)
            if (!name.trim() || !amountValid) return
            onAdd(name.trim(), amount.trim(), treatment, treatment === 'firm_pays' ? category : undefined)
            close()
          }}>{t('oneOff.addButton')}</Button>
        </>
      }
    >
      <div className="grid gap-4">
        <Field label={t('oneOff.name')} required error={tried && !name.trim() ? t('oneOff.nameRequired') : undefined}>
          <Input value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        </Field>
        <Field label={t('oneOff.amount')} required error={tried && !amountValid ? t('oneOff.amountInvalid') : undefined}>
          <Input value={amount} onChange={(e) => setAmount(e.target.value)} inputMode="decimal" unit="₹" />
        </Field>
        <Field label={t('oneOff.treatment')} required>
          <Select value={treatment} onChange={(e) => setTreatment(e.target.value as ChargeTreatment)}>
            {sale
              ? <option value="deduct_from_invoice">{t('oneOff.invoice')}</option>
              : <option value="deduct_from_farmer">{t('oneOff.farmer')}</option>}
            <option value="firm_pays">{t('oneOff.firm')}</option>
            {sale && <option value="other_party">{t('oneOff.otherParty')}</option>}
          </Select>
        </Field>
        {treatment === 'firm_pays' && (
          <Field label={t('oneOff.category')} required>
            <Select value={category} onChange={(e) => setCategory(e.target.value)}>
              {options.map((c) => <option key={c.value} value={c.value}>{c.key ? t(`expenseCategory.${c.key}`) : c.name}</option>)}
            </Select>
          </Field>
        )}
      </div>
    </Dialog>
  )
}
