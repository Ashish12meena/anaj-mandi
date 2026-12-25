import { useState } from 'react'
import { useParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ShieldCheck } from 'lucide-react'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { sameTicks } from '@/features/auth/permissions'
import { errorCode, errorText } from '@/services/api/errorText'
import { PermissionTicks, TicksBar } from './components/PermissionTicks'
import { SettingsLoad } from './components/SettingsLoad'
import { roleName } from './roleName'
import { rolesApi, useFirmRoles, type FirmRole } from './users'

const LIST = '/settings/users?tab=roles'

/**
 * Add a role, or change its name and ticks (docs/permissions-plan.md). Saving changes nobody who
 * already has the role; the Roles list then offers to apply it to them.
 */
export function RolePage() {
  const { t } = useTranslation()
  const { id } = useParams()
  const { firm } = useFirm()
  const roles = useFirmRoles(firm.id)
  if (id === undefined) return <RoleForm key={firm.id} firmId={firm.id} />
  if (!roles.data) return <Panel><SettingsLoad queries={[roles]} /></Panel>

  const role = roles.data.find((r) => r.id === id)
  if (!role) {
    return (
      <Panel>
        <EmptyState icon={ShieldCheck} message={t('errors.ROLE_NOT_FOUND')}
          action={<ActionLink to={LIST} className={buttonVariants({ variant: 'secondary' })}>{t('roles.back')}</ActionLink>} />
      </Panel>
    )
  }
  return <RoleForm key={`${firm.id}-${role.id}`} firmId={firm.id} role={role} />
}

function RoleForm({ firmId, role }: { firmId: string; role?: FirmRole }) {
  const { t } = useTranslation()
  // A starter role is shown translated; left as it is, its stored name is kept.
  const [savedName] = useState(() => (role ? roleName(t, role) : ''))
  const [name, setName] = useState(savedName)
  const [ticks, setTicks] = useState<Set<string>>(() => new Set(role?.permissions))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [taken, setTaken] = useState(false)
  const [error, setError] = useState<string>()

  const ticksChanged = !sameTicks(ticks, new Set(role?.permissions))
  const dirty = name !== savedName || ticksChanged
  const { leave, dialog } = useUnsavedGuard(dirty)
  const nameError = tried && !name.trim() ? t('roles.nameRequired') : taken ? t('errors.ROLE_NAME_TAKEN') : undefined

  const save = async () => {
    setTried(true)
    if (saving || !dirty || !name.trim()) return
    setSaving(true)
    setError(undefined)
    try {
      const saved = await rolesApi.save(firmId, role?.id ?? null, {
        name: role && name === savedName ? role.name : name.trim(), permissions: [...ticks],
      })
      leave(role && ticksChanged && saved.users > 0 ? `${LIST}&apply=${saved.id}` : LIST, t('roles.saved', { name: roleName(t, saved) }))
    } catch (e) {
      if (errorCode(e) === 'ROLE_NAME_TAKEN') setTaken(true)
      else setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={role ? t('roles.editTitle', { name: savedName }) : t('roles.addTitle')}
        description={role && role.users > 0 ? t('roles.editNote', { count: role.users }) : t('roles.addNote')} />
      <Panel>
        <PanelBody>
          <Field label={t('roles.name')} required error={nameError} className="w-full sm:w-72">
            <Input value={name} maxLength={60} autoFocus={!role} onChange={(e) => { setName(e.target.value); setTaken(false) }} />
          </Field>
        </PanelBody>
      </Panel>
      <PermissionTicks ticks={ticks} onChange={setTicks} />
      <TicksBar ticks={ticks} error={error ?? nameError}>
        <ActionLink to={LIST} className={buttonVariants({ variant: 'secondary' })}>{t('common.cancel')}</ActionLink>
        <Button loading={saving} disabled={!dirty} onClick={() => void save()}>{t('roles.save')}</Button>
      </TicksBar>
      {dialog}
    </div>
  )
}
