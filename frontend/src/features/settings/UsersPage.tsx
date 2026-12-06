import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, Loader2, Minus, ShieldCheck, UserPlus } from 'lucide-react'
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
import type { Role } from '@/features/auth/session'
import { ApiError } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { permissions } from '@/mocks/settings'
import { useFirmUsers, usersApi, type Member } from './users'

type Action = 'deactivate' | 'reactivate' | 'role'

/**
 * Users and permissions - guideline 8.21, PRD 4.1, 4.6. Owner only. A person the owner adds signs
 * in the first time with their own mobile number (OTP) and sets their own password: the owner never
 * sees or sets it. Nobody changes their own access; a firm always keeps an active owner. Access can
 * be deactivated and given back; history keeps the person's name.
 */
export function UsersPage() {
  const { t } = useTranslation()
  const { firm, role } = useFirm()
  const isOwner = role === 'owner'
  const users = useFirmUsers(firm.id, isOwner)
  const [adding, setAdding] = useState(false)
  const [changing, setChanging] = useState<{ member: Member; action: Action } | null>(null)

  return (
    <div className="space-y-6">
      <PageHeader title={t('users.title')} description={t('users.description', { firm: firm.name })}
        actions={isOwner && <Button onClick={() => setAdding(true)}><UserPlus aria-hidden="true" />{t('users.add')}</Button>} />

      <Panel>
        {!isOwner ? (
          <p className="px-5 py-6 text-sm text-ink-secondary">{t('users.ownerOnly')}</p>
        ) : users.isPending ? (
          <div className="flex justify-center py-16" role="status">
            <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
          </div>
        ) : users.isError ? (
          <div className="space-y-3 px-5 py-6">
            <p className="text-sm text-danger" role="alert">{errorText(t, users.error)}</p>
            <Button variant="secondary" size="sm" onClick={() => void users.refetch()}>{t('mandis.retry')}</Button>
          </div>
        ) : (
          <Table>
            <THead><Tr>
              <Th>{t('users.columns.name')}</Th><Th>{t('users.columns.mobile')}</Th><Th>{t('users.columns.role')}</Th>
              <Th>{t('users.columns.status')}</Th><Th>{t('users.columns.lastActive')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
            </Tr></THead>
            <TBody>
              {users.data.map((m) => (
                <Tr key={m.id} className={m.status === 'deactivated' ? '[&_td]:text-ink-secondary' : undefined}>
                  <Td primary className="font-medium">{m.name}{m.you && <span className="ml-2 text-xs font-normal text-ink-secondary">{t('users.you')}</span>}</Td>
                  <Td className="tabular whitespace-nowrap">{displayMobile(m.mobile)}</Td>
                  <Td>{m.role === 'owner'
                    ? <Badge tone="primary"><ShieldCheck className="size-3" aria-hidden="true" />{t('shell.roles.owner')}</Badge>
                    : <Badge tone="neutral">{t('shell.roles.staff')}</Badge>}</Td>
                  <Td><Badge tone={m.status === 'active' ? 'success' : m.status === 'invited' ? 'warning' : 'neutral'}>{t(`users.status.${m.status}`)}</Badge></Td>
                  <Td className="whitespace-nowrap">{m.lastActiveAt ? lastActive(m.lastActiveAt) : t('users.neverSignedIn')}</Td>
                  <Td className="whitespace-nowrap text-right">
                    {!m.you && m.status !== 'deactivated' && (
                      <span className="inline-flex gap-1">
                        <Button size="sm" variant="ghost" onClick={() => setChanging({ member: m, action: 'role' })}>{t('users.changeRole')}</Button>
                        <Button size="sm" variant="secondary" onClick={() => setChanging({ member: m, action: 'deactivate' })}>{t('users.deactivate')}</Button>
                      </span>
                    )}
                    {!m.you && m.status === 'deactivated' && (
                      <Button size="sm" variant="secondary" onClick={() => setChanging({ member: m, action: 'reactivate' })}>{t('users.reactivate')}</Button>
                    )}
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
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

      <AddUserDialog firmId={firm.id} open={adding} onClose={() => setAdding(false)} />
      <ChangeDialog firmId={firm.id} changing={changing} onClose={() => setChanging(null)} />
    </div>
  )
}

/** "29 Nov 2026 15:22", in India time. */
function lastActive(iso: string): string {
  const at = new Date(iso)
  const time = at.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Kolkata' })
  return `${formatDate(at.toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' }))} ${time}`
}

function Yes() {
  const { t } = useTranslation()
  return <><Check className="mx-auto size-4 text-success" aria-hidden="true" /><span className="sr-only">{t('users.yes')}</span></>
}

/** Deactivate, reactivate or switch between owner and staff, after a confirmation. */
function ChangeDialog({ firmId, changing, onClose }: { firmId: string; changing: { member: Member; action: Action } | null; onClose: () => void }) {
  const { t } = useTranslation()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const m = changing?.member
  const newRole: Role = m?.role === 'owner' ? 'staff' : 'owner'
  const close = () => { setError(undefined); onClose() }

  const confirm = async () => {
    if (!changing || !m || saving) return
    setSaving(true)
    setError(undefined)
    try {
      if (changing.action === 'role') await usersApi.setRole(firmId, m.id, newRole)
      else if (changing.action === 'deactivate') await usersApi.deactivate(firmId, m.id)
      else await usersApi.reactivate(firmId, m.id)
      toast.success(t(`users.done.${changing.action}`, { name: m.name, role: t(`shell.roles.${newRole}`) }))
      close()
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  // Someone who never signed in goes back to waiting for their first sign-in.
  const body = changing?.action === 'reactivate' && m?.lastActiveAt === null ? 'users.confirm.reactivate.bodyInvited'
    : changing ? `users.confirm.${changing.action}.body` : ''
  return (
    <Dialog
      open={changing !== null}
      onOpenChange={(o) => !o && close()}
      title={changing && m ? t(`users.confirm.${changing.action}.title`, { name: m.name }) : ''}
      description={m ? t(body, { name: m.name, role: t(`shell.roles.${newRole}`) }) : ''}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button variant={changing?.action === 'deactivate' ? 'destructive' : 'primary'} loading={saving} onClick={() => void confirm()}>
            {changing ? t(`users.confirm.${changing.action}.button`) : ''}
          </Button>
        </>
      }
    >
      {error && <p className="text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}

function AddUserDialog({ firmId, open, onClose }: { firmId: string; open: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()} title={t('users.addTitle')} description={t('users.addBody')}>
      {open && <AddUserForm firmId={firmId} onClose={onClose} />}
    </Dialog>
  )
}

function AddUserForm({ firmId, onClose }: { firmId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ name: '', mobile: '', role: 'staff' as Role })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<{ name?: string; mobile?: string; form?: string }>({})
  const errors = {
    name: !v.name.trim() ? t('users.nameRequired') : undefined,
    mobile: !isValidMobile(v.mobile) ? t('users.mobileInvalid') : undefined,
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.name || errors.mobile) return
    setSaving(true)
    try {
      const added = await usersApi.add(firmId, v)
      toast.success(added.status === 'invited'
        ? t('users.addedInvited', { name: added.name, mobile: displayMobile(added.mobile) })
        : t('users.addedActive', { name: added.name }))
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (errorCode(error) === 'MEMBER_ALREADY_ADDED') setServer({ mobile: t('users.alreadyMember') })
      else if (fields.includes('mobile')) setServer({ mobile: t('users.mobileInvalid') })
      else if (fields.includes('name')) setServer({ name: t('users.nameRequired') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4">
      <Field label={t('users.columns.name')} required error={(tried ? errors.name : undefined) ?? server.name} helper={t('users.nameHelper')}>
        <Input value={v.name} maxLength={100} onChange={(e) => { setV((s) => ({ ...s, name: e.target.value })); setServer({}) }} autoFocus />
      </Field>
      <Field label={t('users.columns.mobile')} required error={(tried ? errors.mobile : undefined) ?? server.mobile} helper={t('users.mobileHelper')}>
        <Input value={v.mobile} onChange={(e) => { setV((s) => ({ ...s, mobile: e.target.value })); setServer({}) }} inputMode="tel" placeholder="98xxx xxxxx" />
      </Field>
      <Field label={t('users.columns.role')} required helper={v.role === 'owner' ? t('users.ownerHelper') : undefined}>
        <Select value={v.role} onChange={(e) => setV((s) => ({ ...s, role: e.target.value as Role }))}>
          <option value="staff">{t('shell.roles.staff')}</option>
          <option value="owner">{t('shell.roles.owner')}</option>
        </Select>
      </Field>
      {server.form && <p className="text-sm text-danger" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} onClick={() => void save()}>{t('users.add')}</Button>
      </div>
    </div>
  )
}
