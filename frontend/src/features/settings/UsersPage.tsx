import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Plus, ShieldCheck, UserPlus } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input, Select } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import type { Role } from '@/features/auth/session'
import { ApiError } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { formatDateTime } from '@/utils/format'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { RolesPanel } from './components/RolesPanel'
import { SettingsLoad } from './components/SettingsLoad'
import { roleName } from './roleName'
import { useFirmRoles, useFirmUsers, usersApi, type Member } from './users'

type Action = 'deactivate' | 'reactivate' | 'role'
const TABS = ['users', 'roles'] as const

/**
 * Users and permissions - guideline 8.21, PRD 4.1, docs/permissions-plan.md. Owner only (the page
 * guard sends anyone else away). A person the owner adds signs in the first time with their own mobile
 * number (OTP) and sets their own password: the owner never sees or sets it. Nobody changes their own
 * access; a firm always keeps an active owner. Access can be deactivated and given back; history keeps
 * the person's name. What a staff member may do is on their own page; the Roles tab keeps the presets.
 */
export function UsersPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const tab = TABS.find((k) => k === params.get('tab')) ?? 'users'
  const [adding, setAdding] = useState(false)

  return (
    <div className="space-y-6">
      <PageHeader title={t('users.title')} description={t('users.description', { firm: firm.name })}
        actions={tab === 'users'
          ? <Button onClick={() => setAdding(true)}><UserPlus aria-hidden="true" />{t('users.add')}</Button>
          : <ActionLink to="/settings/users/roles/new" className={buttonVariants()}><Plus aria-hidden="true" />{t('roles.add')}</ActionLink>} />

      <Tabs value={tab} onValueChange={(k) => setParams(k === 'users' ? {} : { tab: k }, { replace: true })}>
        <TabsList>{TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`users.tabs.${k}`)}</TabsTrigger>)}</TabsList>
        <TabsContent value="users"><UsersPanel key={firm.id} firmId={firm.id} /></TabsContent>
        <TabsContent value="roles">
          <RolesPanel key={firm.id} firmId={firm.id} applying={params.get('apply')}
            onApply={(id) => setParams(id === null ? { tab: 'roles' } : { tab: 'roles', apply: id }, { replace: true })} />
        </TabsContent>
      </Tabs>

      <AddUserDialog firmId={firm.id} open={adding} onClose={() => setAdding(false)} />
    </div>
  )
}

function UsersPanel({ firmId }: { firmId: string }) {
  const { t } = useTranslation()
  const users = useFirmUsers(firmId)
  const [changing, setChanging] = useState<{ member: Member; action: Action } | null>(null)
  if (!users.data) return <Panel><SettingsLoad queries={[users]} /></Panel>
  return (
    <Panel>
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
              <Td className="whitespace-nowrap">{m.role === 'owner'
                ? <Badge tone="primary"><ShieldCheck className="size-3" aria-hidden="true" />{t('shell.roles.owner')}</Badge>
                : <>
                    <Badge tone="neutral">{m.firmRole ? roleName(t, m.firmRole) : t('roles.none')}</Badge>
                    {m.customised && <span className="ml-2 text-xs text-ink-secondary">{t('users.customised')}</span>}
                  </>}</Td>
              <Td><Badge tone={m.status === 'active' ? 'success' : m.status === 'invited' ? 'warning' : 'neutral'}>{t(`users.status.${m.status}`)}</Badge></Td>
              <Td className="whitespace-nowrap">{m.lastActiveAt ? formatDateTime(m.lastActiveAt) : t('users.neverSignedIn')}</Td>
              <Td className="whitespace-nowrap text-right">
                {m.status !== 'invited' && (
                  <ActionLink to={`/settings/activity?user=${encodeURIComponent(USE_BACKEND ? m.id : m.name)}`} aria-label={`${t('nav.activity')} ${m.name}`}
                    className={buttonVariants({ size: 'sm', variant: 'ghost' })}>{t('nav.activity')}</ActionLink>
                )}
                {!m.you && m.status !== 'deactivated' && (
                  <span className="inline-flex gap-1">
                    {m.role === 'staff' && (
                      <ActionLink to={`/settings/users/${m.id}`} className={buttonVariants({ size: 'sm', variant: 'secondary' })}>{t('users.permissions')}</ActionLink>
                    )}
                    <Button size="sm" variant="ghost" onClick={() => setChanging({ member: m, action: 'role' })}>
                      {t(m.role === 'owner' ? 'users.makeStaff' : 'users.makeOwner')}
                    </Button>
                    <Button size="sm" variant="ghost" onClick={() => setChanging({ member: m, action: 'deactivate' })}>{t('users.deactivate')}</Button>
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
      <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('users.passwordNote')}</p>
      <ChangeDialog firmId={firmId} changing={changing} onClose={() => setChanging(null)} />
    </Panel>
  )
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
    : changing?.action === 'role' ? `users.confirm.role.${newRole}`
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
  const roles = useFirmRoles(firmId).data ?? []
  // 'owner', a role's id, or 'staff': the server's default, for when the roles did not load or Staff was deleted.
  const staff = roles.find((r) => r.starterKey === 'staff')
  const [v, setV] = useState<{ name: string; mobile: string; role: string | null }>({ name: '', mobile: '', role: null })
  const chosen = v.role ?? staff?.id ?? 'staff'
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
      const added = await usersApi.add(firmId, {
        name: v.name, mobile: v.mobile, role: chosen === 'owner' ? 'owner' : 'staff',
        firmRoleId: roles.some((r) => r.id === chosen) ? chosen : undefined,
      })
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
      <Field label={t('users.columns.role')} required helper={t(chosen === 'owner' ? 'users.ownerHelper' : 'users.roleHelper')}>
        <Select value={chosen} onChange={(e) => setV((s) => ({ ...s, role: e.target.value }))}>
          {!staff && <option value="staff">{t('shell.roles.staff')}</option>}
          {roles.map((r) => <option key={r.id} value={r.id}>{roleName(t, r)}</option>)}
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
