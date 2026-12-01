import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { firms, type Firm } from '@/mocks/data'

/**
 * The active firm (guideline 3.3-3.4): always visible, switched deliberately. A form with
 * unsaved changes registers itself, and switching firm then asks before discarding.
 * Design phase: firms come from src/mocks; later from the logged-in user's memberships.
 */
type FirmContextValue = {
  firm: Firm
  firms: Firm[]
  requestSwitch: (firmId: string) => void
  /** A page with unsaved changes calls this with true; false (or unmount) clears it. */
  setUnsaved: (unsaved: boolean) => void
}

const FirmContext = createContext<FirmContextValue | null>(null)

export function FirmProvider({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [firmId, setFirmId] = useState(firms[0].id)
  const [pending, setPending] = useState<string | null>(null)
  const unsaved = useRef(false)

  const switchNow = useCallback((id: string) => {
    unsaved.current = false
    setFirmId(id)
    navigate('/')            // another firm's data: start from its dashboard
  }, [navigate])

  const value = useMemo<FirmContextValue>(() => ({
    firm: firms.find((f) => f.id === firmId) ?? firms[0],
    firms,
    requestSwitch: (id) => {
      if (id === firmId) return
      if (unsaved.current) setPending(id)
      else switchNow(id)
    },
    setUnsaved: (value) => { unsaved.current = value },
  }), [firmId, switchNow])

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
            <Button variant="destructive" onClick={() => { const id = pending!; setPending(null); switchNow(id) }}>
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
