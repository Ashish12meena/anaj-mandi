import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PERMISSIONS } from '@/features/auth/permissions'
import { errorText } from '@/services/api/errorText'
import { roleName } from '../roleName'
import { rolesApi, useFirmRoles, useFirmUsers, type FirmRole, type Member } from '../users'
import { SettingsLoad } from './SettingsLoad'

/** The firm's roles: how many people have each, edit, delete, and copy a role's ticks onto them. */
export function RolesPanel({ firmId, applying, onApply }: {
  firmId: string
  /** The role whose "apply" dialog is open, or null; kept in the address so saving a role can open it. */
  applying: string | null
  onApply: (roleId: string | null) => void
}) {
  const { t } = useTranslation()
  const roles = useFirmRoles(firmId)
  const users = useFirmUsers(firmId)
  const [deleting, setDeleting] = useState<FirmRole | null>(null)
  if (!roles.data || !users.data) return <Panel><SettingsLoad queries={[roles, users]} /></Panel>

  /** People who have the role with other ticks than it has now. */
  const differing = (role: FirmRole) => users.data.filter((m) => m.firmRole?.id === role.id && m.customised)
  const applyRole = roles.data.find((r) => r.id === applying)

  return (
    <Panel>
      <Table>
        <THead><Tr>
          <Th>{t('roles.columns.role')}</Th><Th>{t('roles.columns.permissions')}</Th><Th>{t('roles.columns.users')}</Th>
          <Th><span className="sr-only">{t('common.actions')}</span></Th>
        </Tr></THead>
        <TBody>
          <Tr>
            <Td primary className="font-medium">{t('shell.roles.owner')}</Td><Td>{t('roles.everything')}</Td>
            <Td className="tabular">{users.data.filter((m) => m.role === 'owner' && m.status !== 'deactivated').length}</Td><Td />
          </Tr>
          {roles.data.map((r) => (
            <Tr key={r.id}>
              <Td primary className="font-medium">{roleName(t, r)}</Td>
              <Td className="tabular whitespace-nowrap">{t('permissions.count', { count: r.permissions.length, total: PERMISSIONS.length })}</Td>
              <Td className="tabular">{r.users}</Td>
              <Td className="whitespace-nowrap text-right">
                <span className="inline-flex gap-1">
                  {differing(r).length > 0 && <Button size="sm" variant="ghost" onClick={() => onApply(r.id)}>{t('roles.apply')}</Button>}
                  <ActionLink to={`/settings/users/roles/${r.id}`} className={buttonVariants({ size: 'sm', variant: 'secondary' })}>{t('roles.edit')}</ActionLink>
                  <Button size="sm" variant="ghost" onClick={() => setDeleting(r)}>{t('roles.delete')}</Button>
                </span>
              </Td>
            </Tr>
          ))}
        </TBody>
      </Table>
      <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('roles.note')}</p>
      {applyRole && differing(applyRole).length > 0 && (
        <ApplyDialog key={applyRole.id} firmId={firmId} role={applyRole} people={differing(applyRole)} onClose={() => onApply(null)} />
      )}
      {deleting && <DeleteDialog firmId={firmId} role={deleting} onClose={() => setDeleting(null)} />}
    </Panel>
  )
}

/** The owner sees who would change and by how much, and can leave people out. */
function ApplyDialog({ firmId, role, people, onClose }: { firmId: string; role: FirmRole; people: Member[]; onClose: () => void }) {
  const { t } = useTranslation()
  const [left, setLeft] = useState<string[]>([])
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const chosen = people.filter((m) => !left.includes(m.id))
  const name = roleName(t, role)

  const apply = async () => {
    if (saving || chosen.length === 0) return
    setSaving(true)
    setError(undefined)
    try {
      await rolesApi.apply(firmId, role.id, chosen.map((m) => m.id))
      toast.success(t('roles.applied', { name, count: chosen.length }))
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <Dialog open onOpenChange={(o) => !o && !saving && onClose()} title={t('roles.applyTitle', { name })} description={t('roles.applyBody')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('roles.notNow')}</Button>
          <Button loading={saving} disabled={chosen.length === 0} onClick={() => void apply()}>{t('roles.applyButton', { count: chosen.length })}</Button>
        </>
      }>
      <ul className="divide-y divide-line">
        {people.map((m) => {
          const gains = role.permissions.filter((k) => !m.permissions.includes(k)).length
          const loses = m.permissions.filter((k) => !role.permissions.includes(k)).length
          return (
            <li key={m.id}>
              <label className="flex cursor-pointer items-start gap-3 py-2.5 text-sm">
                <input type="checkbox" className="mt-0.5 size-4 accent-[var(--color-primary)]" checked={!left.includes(m.id)}
                  onChange={(e) => setLeft((s) => (e.target.checked ? s.filter((x) => x !== m.id) : [...s, m.id]))} />
                <span>
                  <span className="font-medium text-ink">{m.name}</span>
                  {m.status === 'deactivated' && <Badge tone="neutral" className="ml-2">{t('users.status.deactivated')}</Badge>}
                  <span className="block text-xs text-ink-secondary">{t('roles.gainsLoses', { gains, loses })}</span>
                </span>
              </label>
            </li>
          )
        })}
      </ul>
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}

function DeleteDialog({ firmId, role, onClose }: { firmId: string; role: FirmRole; onClose: () => void }) {
  const { t } = useTranslation()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const name = roleName(t, role)
  const remove = async () => {
    if (saving) return
    setSaving(true)
    setError(undefined)
    try {
      await rolesApi.remove(firmId, role.id)
      toast.success(t('roles.deleted', { name }))
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }
  return (
    <Dialog open onOpenChange={(o) => !o && !saving && onClose()} title={t('roles.deleteTitle', { name })}
      description={role.users > 0 ? t('roles.deleteBodyUsers', { count: role.users }) : t('roles.deleteBody')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button variant="destructive" loading={saving} onClick={() => void remove()}>{t('roles.delete')}</Button>
        </>
      }>
      {error && <p className="text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
