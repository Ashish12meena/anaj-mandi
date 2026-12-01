import { useTranslation } from 'react-i18next'
import { Building2, Check, ChevronDown, Languages, LogOut, Menu, UserRound } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import {
  DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuLabel, DropdownMenuSeparator, DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { useFirm } from '@/app/providers/FirmProvider'
import { LANGUAGES, setLanguage, type Language } from '@/i18n'
import { currentUser } from '@/mocks/data'

const LANGUAGE_LABELS: Record<Language, string> = { en: 'English', hi: 'हिंदी' }

/** Guideline 3.3: active firm + switcher, language, user menu. Nothing rarely used. */
export function Topbar({ onOpenMenu }: { onOpenMenu: () => void }) {
  const { t, i18n } = useTranslation()
  const { firm, firms, requestSwitch } = useFirm()

  return (
    <header className="no-print sticky top-0 z-30 flex h-16 shrink-0 items-center gap-3 border-b border-line bg-surface px-4 lg:px-6">
      <button
        type="button"
        onClick={onOpenMenu}
        className="flex size-10 items-center justify-center rounded-md hover:bg-surface-muted lg:hidden"
        aria-label={t('shell.openMenu')}
      >
        <Menu className="size-5" aria-hidden="true" />
      </button>

      {/* Active firm: always visible, switched deliberately (guideline 3.4) */}
      <DropdownMenu>
        <DropdownMenuTrigger className="flex min-w-0 items-center gap-2 rounded-md border border-line px-3 py-1.5 text-left hover:bg-surface-muted">
          <Building2 className="size-4 shrink-0 text-primary" aria-hidden="true" />
          <span className="min-w-0">
            <span className="block text-xs text-ink-secondary">{t('shell.activeFirm')}</span>
            <span className="block truncate text-sm font-semibold text-ink">{firm.name}</span>
          </span>
          <ChevronDown className="size-4 shrink-0 text-ink-secondary" aria-hidden="true" />
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="min-w-64">
          <DropdownMenuLabel>{t('shell.switchFirm')}</DropdownMenuLabel>
          {firms.map((f) => (
            <DropdownMenuItem key={f.id} onSelect={() => requestSwitch(f.id)}>
              <span className="flex-1">
                <span className="block font-medium">{f.name}</span>
                <span className="block text-xs text-ink-secondary">{f.city}</span>
              </span>
              {f.id === firm.id && <Check className="text-primary" aria-label="Active" />}
            </DropdownMenuItem>
          ))}
        </DropdownMenuContent>
      </DropdownMenu>

      <div className="ml-auto flex items-center gap-2">
        <Badge tone="warning" className="hidden md:inline-flex">{t('shell.designPreview')}</Badge>

        <DropdownMenu>
          <DropdownMenuTrigger className="flex h-10 items-center gap-2 rounded-md px-3 text-sm hover:bg-surface-muted" aria-label={t('shell.language')}>
            <Languages className="size-4" aria-hidden="true" />
            <span className="hidden sm:inline">{LANGUAGE_LABELS[i18n.language as Language]}</span>
          </DropdownMenuTrigger>
          <DropdownMenuContent>
            {LANGUAGES.map((lng) => (
              <DropdownMenuItem key={lng} onSelect={() => setLanguage(lng)}>
                <span className="flex-1" lang={lng}>{LANGUAGE_LABELS[lng]}</span>
                {i18n.language === lng && <Check className="text-primary" aria-hidden="true" />}
              </DropdownMenuItem>
            ))}
          </DropdownMenuContent>
        </DropdownMenu>

        <DropdownMenu>
          <DropdownMenuTrigger className="flex h-10 items-center gap-2 rounded-md px-2 hover:bg-surface-muted" aria-label={t('shell.account')}>
            <span className="flex size-8 items-center justify-center rounded-full bg-primary-subtle text-primary">
              <UserRound className="size-4" aria-hidden="true" />
            </span>
            <span className="hidden text-left xl:block">
              <span className="block text-sm font-medium text-ink">{currentUser.name}</span>
              <span className="block text-xs text-ink-secondary">{t(`shell.roles.${currentUser.role}`)}</span>
            </span>
          </DropdownMenuTrigger>
          <DropdownMenuContent>
            <DropdownMenuLabel>
              <span className="block text-sm text-ink">{currentUser.name}</span>
              <span className="block">{currentUser.mobile}</span>
            </DropdownMenuLabel>
            <DropdownMenuSeparator />
            <DropdownMenuItem disabled>
              <LogOut aria-hidden="true" /> {t('shell.signOut')}
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      </div>
    </header>
  )
}
