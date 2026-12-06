import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { ApiError } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { farmersApi, useFarmers } from '@/features/farmers/farmers'
import { clientsApi, useClients } from '@/features/clients/clients'
import { useGodowns } from '@/features/stock/godowns'
import { useCrops } from '../crops'
import { emptyMoneyAccount, moneyAccountsApi, useMoneyAccounts, type MoneyAccountInput } from '@/features/cash-bank/moneyAccounts'
import { emptyOpening, openingBalancesApi, SECTION_TYPE, stockValue, type OpeningBalances, type OpeningSection } from '../openingBalances'

const NEW_ACCOUNT = '__new'
const AMOUNT = /^\d+(\.\d{1,2})?$/
const QTY = /^\d+(\.\d{1,3})?$/
const COST = /^\d+(\.\d{1,4})?$/

/**
 * One dialog for every opening-balance section (PRD 16.2), dated on the go-live date. The lists are
 * the firm's own: cash/bank accounts (with "New bank account"), farmers and clients (with "Add new"),
 * active godowns and crops, expense categories. The server checks everything again.
 */
export function AddOpeningDialog({ firmId, section, data, onClose }: {
  firmId: string
  section: OpeningSection | null
  data: OpeningBalances
  onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog
      open={section !== null}
      onOpenChange={(o) => !o && onClose()}
      title={section ? t(`opening.add.${section}`) : ''}
      description={t('opening.dated', { date: formatDate(data.goLiveDate) })}
    >
      {section && <OpeningForm firmId={firmId} section={section} data={data} onClose={onClose} />}
    </Dialog>
  )
}

function OpeningForm({ firmId, section, data, onClose }: { firmId: string; section: OpeningSection; data: OpeningBalances; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const type = SECTION_TYPE[section]
  const [v, setV] = useState(emptyOpening(type))
  const [account, setAccount] = useState<MoneyAccountInput>(emptyMoneyAccount)
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const accounts = useMoneyAccounts(firmId).data ?? []
  const farmers = useFarmers(firmId).data ?? []
  const clients = useClients(firmId).data ?? []
  const godowns = (useGodowns(firmId).data?.godowns ?? []).filter((g) => g.isActive)
  const crops = (useCrops(firmId).data?.crops ?? []).filter((c) => c.isActive)
  const active = data.entries.filter((e) => e.status === 'active')
  // An account already entered is not offered again (one opening balance per account).
  const freeAccounts = accounts.filter((a) => a.isActive && !active.some((e) => e.moneyAccount?.id === a.id))
  const isParty = type === 'farmer' || type === 'client'
  const ns = type === 'farmer' ? 'farmers' : 'clients'
  const value = type === 'stock' ? stockValue(v.quantityKg, v.costPerKg) : null
  const newAccount = type === 'money_account' && v.moneyAccountId === NEW_ACCOUNT

  const required = t('money.required')
  const errors: Record<string, string | undefined> = {
    moneyAccountId: type === 'money_account' && !v.moneyAccountId ? required : undefined,
    accountName: newAccount && !account.name.trim() ? required : undefined,
    partyId: isParty && !v.partyId ? required : undefined,
    godownId: type === 'stock' && !v.godownId ? required : undefined,
    cropId: type === 'stock' && !v.cropId ? required : undefined,
    expenseCategoryId: type === 'unpaid_expense' && !v.expenseCategoryId ? required : undefined,
    amount: type !== 'stock' && (!AMOUNT.test(v.amount.trim()) || Number(v.amount) === 0) ? t('money.amountInvalid') : undefined,
    quantityKg: type === 'stock' && (!QTY.test(v.quantityKg.trim()) || Number(v.quantityKg) <= 0) ? t('stock.invalidQty') : undefined,
    costPerKg: type === 'stock' && (!COST.test(v.costPerKg.trim()) || Number(v.costPerKg) <= 0) ? t('opening.costRequired') : undefined,
    bagCount: type === 'stock' && v.bagCount.trim() && !/^\d+$/.test(v.bagCount.trim()) ? t('opening.bagsInvalid') : undefined,
  }
  const shown = (field: string) => (tried ? errors[field] : undefined) ?? server[field]

  async function save() {
    setTried(true)
    setServer({})
    if (Object.values(errors).some(Boolean)) return
    setSaving(true)
    try {
      let moneyAccountId = v.moneyAccountId
      if (newAccount) moneyAccountId = (await moneyAccountsApi.add(firmId, { ...account, type: 'bank' })).id
      await openingBalancesApi.add(firmId, { ...v, moneyAccountId })
      toast.success(t('opening.saved'))
      onClose()
    } catch (e) {
      if (e instanceof ApiError && e.errors.length) {
        const byField = Object.fromEntries(e.errors.map((f) => [f.field === 'name' ? 'accountName' : f.field, f.message]))
        setServer(byField)
      } else {
        setServer({ form: errorText(t, e) })
      }
    } finally {
      setSaving(false)
    }
  }

  const partyList = (type === 'farmer' ? farmers : clients).filter((p) => p.isActive)

  return (
    <>
      <div className="grid gap-4 sm:grid-cols-2">
        {type === 'money_account' && (
          <>
            <Field label={t('opening.columns.account')} required error={shown('moneyAccountId')} className="sm:col-span-2">
              <Select value={v.moneyAccountId} onChange={set('moneyAccountId')}>
                <option value="">{t('opening.chooseAccount')}</option>
                {freeAccounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
                <option value={NEW_ACCOUNT}>{t('opening.newBankAccount')}</option>
              </Select>
            </Field>
            {newAccount && (
              <>
                <Field label={t('opening.bank.name')} required error={shown('accountName')} helper={t('opening.bank.nameHelper')}>
                  <Input value={account.name} maxLength={100} onChange={(e) => setAccount((a) => ({ ...a, name: e.target.value }))} />
                </Field>
                <Field label={t('opening.bank.bankName')}>
                  <Input value={account.bankName} maxLength={100} onChange={(e) => setAccount((a) => ({ ...a, bankName: e.target.value }))} />
                </Field>
                <Field label={t('opening.bank.last4')} error={server.accountNoLast4}>
                  <Input inputMode="numeric" maxLength={4} value={account.accountNoLast4} onChange={(e) => setAccount((a) => ({ ...a, accountNoLast4: e.target.value }))} />
                </Field>
                <Field label={t('opening.bank.ifsc')} error={server.ifsc}>
                  <Input maxLength={11} value={account.ifsc} onChange={(e) => setAccount((a) => ({ ...a, ifsc: e.target.value.toUpperCase() }))} />
                </Field>
              </>
            )}
            {(newAccount || accounts.find((a) => a.id === v.moneyAccountId)?.type === 'bank') && (
              <Field label={t('opening.columns.direction')}>
                <Select value={v.negative ? 'overdrawn' : 'balance'} onChange={(e) => setV((s) => ({ ...s, negative: e.target.value === 'overdrawn' }))}>
                  <option value="balance">{t('opening.bank.inAccount')}</option>
                  <option value="overdrawn">{t('opening.bank.overdrawn')}</option>
                </Select>
              </Field>
            )}
          </>
        )}
        {isParty && (
          <>
            <Field label={t(type === 'farmer' ? 'opening.columns.farmer' : 'opening.columns.client')} required error={shown('partyId')} className="sm:col-span-2">
              <PartyPicker
                parties={partyList}
                value={v.partyId}
                onChange={(id) => setV((s) => ({ ...s, partyId: id }))}
                title={t(type === 'farmer' ? 'farmers.choose' : 'clients.choose')}
                placeholder={t(type === 'farmer' ? 'newPurchase.fields.farmerSearch' : 'newSale.fields.clientSearch')}
                noneLabel={t(type === 'farmer' ? 'newPurchase.fields.noFarmer' : 'newSale.fields.noClient')}
                addLabel={t(type === 'farmer' ? 'newPurchase.fields.addFarmer' : 'newSale.fields.addClient')}
                balanceWords={{ positive: t(`${ns}.owes`), negative: t(`${ns}.advance`), settled: t(`${ns}.settled`) }}
                renderAdd={({ open, onOpenChange, onAdded }) => (
                  <PartyFormDialog kind={type === 'farmer' ? 'farmer' : 'client'} api={type === 'farmer' ? farmersApi : clientsApi}
                    firmId={firmId} open={open} onOpenChange={onOpenChange}
                    onSaved={(p) => onAdded({ id: p.id })} />
                )}
              />
            </Field>
            <Field label={t('opening.columns.direction')} required>
              <Select value={v.negative ? 'advance' : 'owes'} onChange={(e) => setV((s) => ({ ...s, negative: e.target.value === 'advance' }))}>
                <option value="owes">{t(`opening.direction.${type}.owes`)}</option>
                <option value="advance">{t(`opening.direction.${type}.advance`)}</option>
              </Select>
            </Field>
          </>
        )}
        {type === 'unpaid_expense' && (
          <>
            <Field label={t('expenses.category')} required error={shown('expenseCategoryId')}>
              <Select value={v.expenseCategoryId} onChange={set('expenseCategoryId')}>
                <option value="">{t('opening.chooseCategory')}</option>
                {data.expenseCategories.filter((c) => c.isActive).map((c) => (
                  <option key={c.id} value={c.id}>{c.key ? t(`expenseCategory.${c.key}`) : pickName({ name_en: c.nameEn, name_hi: c.nameHi }, i18n.language)}</option>
                ))}
              </Select>
            </Field>
            <Field label={t('expenses.payee')}><Input value={v.payeeName} maxLength={100} onChange={set('payeeName')} /></Field>
          </>
        )}
        {type !== 'stock' && (
          <Field label={t('opening.columns.amount')} required error={shown('amount')}>
            <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
          </Field>
        )}
        {type === 'stock' && (
          <>
            <Field label={t('stock.columns.godown')} required error={shown('godownId')}>
              <Select value={v.godownId} onChange={set('godownId')}>
                <option value="">{t('opening.chooseGodown')}</option>
                {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
              </Select>
            </Field>
            <Field label={t('stock.columns.crop')} required error={shown('cropId')}>
              <Select value={v.cropId} onChange={set('cropId')}>
                <option value="">{t('opening.chooseCrop')}</option>
                {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
              </Select>
            </Field>
            <Field label={t('stock.quantity')} required error={shown('quantityKg')}><Input inputMode="decimal" unit={t('common.kg')} value={v.quantityKg} onChange={set('quantityKg')} /></Field>
            <Field label={t('opening.bags')} error={shown('bagCount')}><Input inputMode="numeric" unit={t('common.bags')} value={v.bagCount} onChange={set('bagCount')} /></Field>
            <Field label={t('stock.columns.avgCost')} required error={shown('costPerKg')} helper={t('opening.costHelper')}>
              <Input inputMode="decimal" unit="₹" value={v.costPerKg} onChange={set('costPerKg')} />
            </Field>
            <div className="self-end pb-2 text-sm">
              <span className="text-ink-secondary">{t('stock.columns.value')}: </span>
              <span className="tabular font-semibold">{value ? formatRupees(value) : '–'}</span>
            </div>
          </>
        )}
        <Field label={t('opening.columns.note')} helper={type === 'stock' ? t('opening.stockNoteHelper') : undefined}
          className={type === 'money_account' && !newAccount ? undefined : 'sm:col-span-2'}>
          <Input value={v.notes} maxLength={300} onChange={set('notes')} />
        </Field>
      </div>
      {server.form && <p className="mt-4 text-sm text-danger" role="alert">{server.form}</p>}
      <div className="mt-6 flex justify-end gap-2">
        <Button variant="secondary" disabled={saving} onClick={onClose}>{t('common.cancel')}</Button>
        <Button disabled={saving} onClick={() => void save()}>
          {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{t('opening.save')}
        </Button>
      </div>
    </>
  )
}
