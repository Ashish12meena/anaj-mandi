import type { TFunction } from 'i18next'

/** The English names the starter roles are stored with (backend StarterRoles.java). */
const STARTER_NAMES: Record<string, string> = {
  staff: 'Staff', buying_agent: 'Buying agent', accountant: 'Accountant', godown_keeper: 'Godown keeper',
}

/** A role's name as shown: a starter role is translated until the owner renames it; any other name is data. */
export function roleName(t: TFunction, role: { name: string; starterKey: string | null }): string {
  return role.starterKey && STARTER_NAMES[role.starterKey] === role.name ? t(`roles.starter.${role.starterKey}`) : role.name
}
