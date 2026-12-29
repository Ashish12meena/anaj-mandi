import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { PageLoading } from '@/components/feedback/PageLoading'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { USE_BACKEND } from '@/app/config'
import { auth, useSession, type Role, type Session } from '@/features/auth/session'
import { accessOf, type Access } from '@/features/auth/permissions'
import { errorText } from '@/services/api/errorText'
import { printableAddress, useFirmSettings, type FirmSettings } from '@/features/settings/firmSettings'
import { displayMobile } from '@/utils/mobile'
import { currentUser, firms as demoFirms, type Firm } from '@/mocks/data'

/**
 * The active firm (guideline 3.3-3.4): always visible, switched deliberately. A form with
 * unsaved changes registers itself, and switching firm then asks before discarding.
 *
 * Backend mode: the firms are the signed-in user's memberships (GET /api/v1/me) and switching is
 * saved on the server (PUT /api/v1/me/active-firm). Design preview: the sample firms.
 * In both, the active firm's profile and settings come from features/settings/firmSettings, so a
 * saved change shows everywhere (bills, top bar, lock banner) at once.
 */
type FirmContextValue = Access & {
  firm: Firm
  firms: Firm[]
  /** The user's role in the active firm. To decide what a screen shows, ask `can` / `canOpen` instead. */
  role: Role
  requestSwitch: (firmId: string) => void
  /** A page with unsaved changes calls this with true; false (or unmount) clears it. */
  setUnsaved: (unsaved: boolean) => void
}

const FirmContext = createContext<FirmContextValue | null>(null)

/**
 * A membership from the server shown as a Firm. The list only needs id, name and city; the
 * active firm's other fields come from its settings (withSettings).
 */
function toFirm(f: Session['firms'][number]): Firm {
  return {
    id: f.id, name: f.name, city: f.city, address: '', mobile: '', businessInfo: '', lockDate: null,
    stockReceiptMode: 'on_confirm', defaultBillLanguage: 'en', goLiveDate: '',
  }
}

function withSettings(firm: Firm, s: FirmSettings | undefined): Firm {
  if (!s || s.id !== firm.id) return firm
  return {
    ...firm, name: s.name, city: s.city || firm.city, address: printableAddress(s), mobile: displayMobile(s.mobile),
    businessInfo: s.businessInfo, lockDate: s.lockDate, stockReceiptMode: s.stockReceiptMode,
    defaultBillLanguage: s.defaultBillLanguage, goLiveDate: s.goLiveDate,
  }
}

export function FirmProvider({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const [demoFirmId, setDemoFirmId] = useState(demoFirms[0].id)
  const [pending, setPending] = useState<string | null>(null)
  const unsaved = useRef(false)

  const firms = useMemo(
    () => (USE_BACKEND ? (session?.firms ?? []).map(toFirm) : demoFirms),
    [session?.firms],
  )
  const activeId = USE_BACKEND ? (session?.activeFirmId ?? firms[0]?.id) : demoFirmId
  const role: Role = USE_BACKEND
    ? (session?.firms.find((f) => f.id === activeId)?.role ?? 'staff')
    : currentUser.role
  const ticks = session?.permissions
  const access = useMemo(() => accessOf(role, ticks ?? []), [role, ticks])

  const switchNow = useCallback(async (id: string) => {
    unsaved.current = false
    if (USE_BACKEND) {
      try {
        await auth.switchFirm(id)
      } catch (error) {
        toast.error(errorText(t, error))
        return
      }
    } else {
      setDemoFirmId(id)
    }
    navigate('/')            // another firm's data: start from its dashboard
  }, [navigate, t])

  const listed = firms.find((f) => f.id === activeId) ?? firms[0]
  const settings = useFirmSettings(listed?.id)
  const firm = useMemo(() => (listed ? withSettings(listed, settings.data) : undefined), [listed, settings.data])
  const firmId = firm?.id
  const requestSwitch = useCallback((id: string) => {
    if (id === firmId) return
    if (unsaved.current) setPending(id)
    else void switchNow(id)
  }, [firmId, switchNow])
  const setUnsaved = useCallback((value: boolean) => { unsaved.current = value }, [])

  const value = useMemo<FirmContextValue | null>(
    () => (firm ? { firm, firms, role, ...access, requestSwitch, setUnsaved } : null),
    [firm, firms, role, access, requestSwitch, setUnsaved],
  )

  // Signed in without a firm cannot reach here (RequireAuth sends them to Create firm).
  if (!firm) return null
  // Bills and dates need the real profile: wait for it (a failed load keeps the basic firm).
  if (USE_BACKEND && settings.isPending) return <PageLoading />

  return (
    <FirmContext.Provider value={value}>
      {children}
      <Dialog
        open={pending !== null}
        onOpenChange={(open) => !open && setPending(null)}
        title={t('common.unsavedTitle')}
        description={t('common.unsavedFirmBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setPending(null)}>{t('common.stay')}</Button>
            <Button variant="destructive" onClick={() => { const id = pending!; setPending(null); void switchNow(id) }}>
              {t('common.discard')}
            </Button>
          </>
        }
      />
    </FirmContext.Provider>
  )
}

export function useFirm() {
  const value = useContext(FirmContext)
  if (!value) throw new Error('useFirm must be used inside FirmProvider')
  return value
}
