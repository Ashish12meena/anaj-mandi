import { useState } from 'react'
import { useParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { UserRound } from 'lucide-react'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { sameTicks } from '@/features/auth/permissions'
import { errorText } from '@/services/api/errorText'
import { displayMobile } from '@/utils/mobile'
import { PermissionTicks, TicksBar } from './components/PermissionTicks'
import { SettingsLoad } from './components/SettingsLoad'
import { roleName } from './roleName'
import { useFirmRoles, useFirmUsers, usersApi, type FirmRole, type Member } from './users'

const LIST = '/settings/users'

/**
 * What one staff member may do (docs/permissions-plan.md). Choosing a role fills the ticks; the
 * owner then changes any of them. The ticks are what counts: the role is only remembered.
 */
export function MemberPermissionsPage() {
  const { t } = useTranslation()
  const { id } = useParams()
  const { firm } = useFirm()
  const users = useFirmUsers(firm.id)
  const roles = useFirmRoles(firm.id)
  if (!users.data || !roles.data) return <Panel><SettingsLoad queries={[users, roles]} /></Panel>

  const member = users.data.find((m) => m.id === id)
  if (!member || member.role === 'owner' || member.you) {
    return (
      <Panel>
        <EmptyState icon={UserRound} message={t(!member ? 'errors.MEMBER_NOT_FOUND' : member.role === 'owner' ? 'errors.MEMBER_IS_OWNER' : 'errors.MEMBER_IS_YOU')}
          action={<ActionLink to={LIST} className={buttonVariants({ variant: 'secondary' })}>{t('permissions.backToUsers')}</ActionLink>} />
      </Panel>
    )
  }
  return <MemberForm key={`${firm.id}-${member.id}`} firmId={firm.id} member={member} roles={roles.data} />
}

function MemberForm({ firmId, member, roles }: { firmId: string; member: Member; roles: FirmRole[] }) {
  const { t } = useTranslation()
  const savedRole = member.firmRole?.id ?? ''
  const [roleId, setRoleId] = useState(savedRole)
  const [ticks, setTicks] = useState<Set<string>>(() => new Set(member.permissions))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()

  const role = roles.find((r) => r.id === roleId)
  const customised = role !== undefined && !sameTicks(ticks, new Set(role.permissions))
  const dirty = roleId !== savedRole || !sameTicks(ticks, new Set(member.permissions))
  const { leave, dialog } = useUnsavedGuard(dirty)

  const choose = (next: string) => {
    setRoleId(next)
    const chosen = roles.find((r) => r.id === next)
    if (chosen) setTicks(new Set(chosen.permissions))
  }
  const save = async () => {
    if (saving || !dirty) return
    setSaving(true)
    setError(undefined)
    try {
      await usersApi.setPermissions(firmId, member.id, role?.id ?? null, [...ticks])
      leave(LIST, t('permissions.memberSaved', { name: member.name }))
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('permissions.memberTitle', { name: member.name })}
        description={`${displayMobile(member.mobile)} · ${t(`users.status.${member.status}`)}`} />
      <Panel>
        <PanelBody className="flex flex-wrap items-end gap-4">
          <Field label={t('permissions.startFrom')} className="w-full sm:w-72" helper={t(customised ? 'permissions.customisedNote' : 'permissions.startFromNote')}>
            <Select value={role ? roleId : ''} onChange={(e) => choose(e.target.value)}>
              <option value="">{t('roles.none')}</option>
              {roles.map((r) => <option key={r.id} value={r.id}>{roleName(t, r)}</option>)}
            </Select>
          </Field>
          {customised && (
            <Button variant="secondary" className="sm:mb-5.5" onClick={() => setTicks(new Set(role.permissions))}>
              {t('permissions.resetToRole', { role: roleName(t, role) })}
            </Button>
          )}
        </PanelBody>
      </Panel>
      <PermissionTicks ticks={ticks} onChange={setTicks} />
      <TicksBar ticks={ticks} error={error}>
        <ActionLink to={LIST} className={buttonVariants({ variant: 'secondary' })}>{t('common.cancel')}</ActionLink>
        <Button loading={saving} disabled={!dirty} onClick={() => void save()}>{t('permissions.save')}</Button>
      </TicksBar>
      {dialog}
    </div>
  )
}
