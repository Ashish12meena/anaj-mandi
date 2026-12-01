import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, Minus, ShieldCheck, UserPlus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input, Select } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { formatDate } from '@/utils/format'
import { members, permissions, type Member } from '@/mocks/settings'

const MOBILE = /^(\+91[\s-]?)?[6-9]\d{4}\s?\d{5}$/

/**
 * Users and permissions - guideline 8.21, PRD 4.1, 4.6. Owner only. A staff member signs in
 * with their own mobile number (OTP) and sets their own password: the owner never sees or sets
 * it. Access can be deactivated and reactivated; history keeps the person's name.
 */
export function UsersPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const [adding, setAdding] = useState(false)
  const [changing, setChanging] = useState<{ member: Member; action: 'deactivate' | 'reactivate' | 'role' } | null>(null)
  const owners = members.filter((m) => m.role === 'owner' && m.status === 'active').length
  const lastOwner = (m: Member) => m.role === 'owner' && owners <= 1

  return (
    <div className="space-y-6">
      <PageHeader title={t('users.title')} description={t('users.description', { firm: firm.name })}
        actions={<Button onClick={() => setAdding(true)}><UserPlus aria-hidden="true" />{t('users.add')}</Button>} />

      <Panel>
        <Table>
          <THead><Tr>
            <Th>{t('users.columns.name')}</Th><Th>{t('users.columns.mobile')}</Th><Th>{t('users.columns.role')}</Th>
            <Th>{t('users.columns.status')}</Th><Th>{t('users.columns.lastActive')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr></THead>
          <TBody>
            {members.map((m) => (
              <Tr key={m.id} className={m.status === 'deactivated' ? '[&_td]:text-ink-secondary' : undefined}>
                <Td primary className="font-medium">{m.name}{m.you && <span className="ml-2 text-xs font-normal text-ink-secondary">{t('users.you')}</span>}</Td>
                <Td className="tabular whitespace-nowrap">{m.mobile}</Td>
                <Td>{m.role === 'owner' ? <Badge tone="primary"><ShieldCheck className="size-3" aria-hidden="true" />{t('shell.roles.owner')}</Badge> : <Badge tone="neutral">{t('shell.roles.staff')}</Badge>}</Td>
                <Td><Badge tone={m.status === 'active' ? 'success' : m.status === 'invited' ? 'warning' : 'neutral'}>{t(`users.status.${m.status}`)}</Badge></Td>
                <Td className="whitespace-nowrap">{m.lastActive ? `${formatDate(m.lastActive.slice(0, 10))} ${m.lastActive.slice(11, 16)}` : t('users.neverSignedIn')}</Td>
                <Td className="whitespace-nowrap text-right">
                  {!m.you && m.status !== 'deactivated' && (
                    <span className="inline-flex gap-1">
                      <Button size="sm" variant="ghost" disabled={lastOwner(m)} onClick={() => setChanging({ member: m, action: 'role' })}>{t('users.changeRole')}</Button>
                      <Button size="sm" variant="secondary" disabled={lastOwner(m)} onClick={() => setChanging({ member: m, action: 'deactivate' })}>{t('users.deactivate')}</Button>
                    </span>
                  )}
                  {m.status === 'deactivated' && <Button size="sm" variant="secondary" onClick={() => setChanging({ member: m, action: 'reactivate' })}>{t('users.reactivate')}</Button>}
                </Td>
              </Tr>
            ))}
          </TBody>
        </Table>
        <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('users.passwordNote')}</p>
      </Panel>

      <Panel>
        <PanelHeader title={t('users.permissionsTitle')} description={t('users.permissionsNote')} />
        <Table>
          <THead><Tr><Th>{t('users.columns.action')}</Th><Th className="text-center">{t('shell.roles.owner')}</Th><Th className="text-center">{t('shell.roles.staff')}</Th></Tr></THead>
          <TBody>
            {permissions.map((p) => (
              <Tr key={p.key}>
                <Td primary>{t(`users.permissions.${p.key}`)}</Td>
                <Td className="text-center"><Yes /></Td>
                <Td className="text-center">{p.staff ? <Yes /> : <><Minus className="mx-auto size-4 text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('users.no')}</span></>}</Td>
              </Tr>
            ))}
          </TBody>
        </Table>
      </Panel>

      <AddStaffDialog open={adding} onOpenChange={setAdding} />
      <Dialog
        open={changing !== null}
        onOpenChange={(o) => !o && setChanging(null)}
        title={changing ? t(`users.confirm.${changing.action}.title`, { name: changing.member.name }) : ''}
        description={changing ? t(`users.confirm.${changing.action}.body`, { name: changing.member.name, role: t(`shell.roles.${changing.member.role === 'owner' ? 'staff' : 'owner'}`) }) : ''}
        footer={
          <>
            <Button variant="secondary" onClick={() => setChanging(null)}>{t('common.cancel')}</Button>
            <Button variant={changing?.action === 'deactivate' ? 'destructive' : 'primary'} onClick={() => { setChanging(null); toast(t('common.notSaved')) }}>
              {changing ? t(`users.confirm.${changing.action}.button`) : ''}
            </Button>
          </>
        }
      />
    </div>
  )
}

function Yes() {
  const { t } = useTranslation()
  return <><Check className="mx-auto size-4 text-success" aria-hidden="true" /><span className="sr-only">{t('users.yes')}</span></>
}

function AddStaffDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ name: '', mobile: '', role: 'staff' })
  const [tried, setTried] = useState(false)
  const close = () => { setV({ name: '', mobile: '', role: 'staff' }); setTried(false); onOpenChange(false) }
  const errors = { name: !v.name.trim() ? t('users.nameRequired') : undefined, mobile: !MOBILE.test(v.mobile.trim()) ? t('users.mobileInvalid') : undefined }
  const exists = members.find((m) => m.mobile.replace(/\D/g, '').endsWith(v.mobile.replace(/\D/g, '').slice(-10)) && v.mobile.replace(/\D/g, '').length >= 10)
  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('users.addTitle')} description={t('users.addBody')}
      footer={<><Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
        <Button disabled={Boolean(exists)} onClick={() => { setTried(true); if (errors.name || errors.mobile) return; close(); toast(t('common.notSaved')) }}>{t('users.add')}</Button></>}>
      <div className="grid gap-4">
        <Field label={t('users.columns.name')} required error={tried ? errors.name : undefined}><Input value={v.name} onChange={(e) => setV((s) => ({ ...s, name: e.target.value }))} autoFocus /></Field>
        <Field label={t('users.columns.mobile')} required error={tried ? errors.mobile : exists ? t('users.alreadyMember', { name: exists.name }) : undefined} helper={t('users.mobileHelper')}>
          <Input value={v.mobile} onChange={(e) => setV((s) => ({ ...s, mobile: e.target.value }))} inputMode="tel" placeholder="+91 98xxx xxxxx" />
        </Field>
        <Field label={t('users.columns.role')} required>
          <Select value={v.role} onChange={(e) => setV((s) => ({ ...s, role: e.target.value }))}>
            <option value="staff">{t('shell.roles.staff')}</option>
            <option value="owner">{t('shell.roles.owner')}</option>
          </Select>
        </Field>
      </div>
    </Dialog>
  )
}
