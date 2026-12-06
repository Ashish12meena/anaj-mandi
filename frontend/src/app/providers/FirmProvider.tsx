import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { USE_BACKEND } from '@/app/config'
import { auth, useSession, type Role, type Session } from '@/features/auth/session'
import { errorText } from '@/services/api/errorText'
import { currentUser, firms as demoFirms, type Firm } from '@/mocks/data'

/**
 * The active firm (guideline 3.3-3.4): always visible, switched deliberately. A form with
 * unsaved changes registers itself, and switching firm then asks before discarding.
 *
 * Backend mode: the firms are the signed-in user's memberships (GET /api/v1/me) and switching is
 * saved on the server (PUT /api/v1/me/active-firm). Design preview: the sample firms.
 */
type FirmContextValue = {
  firm: Firm
  firms: Firm[]
  /** The user's role in the active firm. */
  role: Role
  requestSwitch: (firmId: string) => void
  /** A page with unsaved changes calls this with true; false (or unmount) clears it. */
  setUnsaved: (unsaved: boolean) => void
}

const FirmContext = createContext<FirmContextValue | null>(null)

/**
 * A membership from the server shown as a Firm. Only id, name and city come from the server so
 * far; the rest are neutral values until the firm profile endpoint exists (the other screens
 * still show sample data).
 */
function toFirm(f: Session['firms'][number]): Firm {
  return {
    id: f.id, name: f.name, city: f.city, address: '', mobile: '', businessInfo: '', lockDate: null,
    stockReceiptMode: 'on_confirm', defaultBillLanguage: 'en', goLiveDate: new Date().toISOString().slice(0, 10),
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

  const firm = firms.find((f) => f.id === activeId) ?? firms[0]
  const firmId = firm?.id
  const requestSwitch = useCallback((id: string) => {
    if (id === firmId) return
    if (unsaved.current) setPending(id)
    else void switchNow(id)
  }, [firmId, switchNow])
  const setUnsaved = useCallback((value: boolean) => { unsaved.current = value }, [])

  const value = useMemo<FirmContextValue | null>(
    () => (firm ? { firm, firms, role, requestSwitch, setUnsaved } : null),
    [firm, firms, role, requestSwitch, setUnsaved],
  )

  // Signed in without a firm cannot reach here (RequireAuth sends them to Create firm).
  if (!firm) return null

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
