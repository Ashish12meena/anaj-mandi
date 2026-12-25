import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { LayoutTemplate, LockKeyhole } from 'lucide-react'
import { buttonVariants } from '@/components/ui/button'
import { Panel } from '@/components/ui/panel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import type { NavItem } from '@/components/navigation/nav'

/** A page of the navigation that is designed in a later round (web-first design phase). */
export function PlannedPage({ item }: { item: NavItem }) {
  const { t } = useTranslation()
  return (
    <div className="space-y-6">
      <PageHeader title={t(`nav.${item.key}`)} />
      <Panel>
        <EmptyState
          icon={LayoutTemplate}
          message={t('planned.body', { section: item.section })}
          action={<Link to="/" className={buttonVariants({ variant: 'secondary' })}>{t('planned.back')}</Link>}
        />
      </Panel>
    </div>
  )
}

/** Shown in place of a page the person's ticks do not include, however they got to its address. */
export function NoPermissionPage() {
  const { t } = useTranslation()
  return (
    <div className="space-y-6">
      <PageHeader title={t('noPermission.title')} />
      <Panel>
        <EmptyState
          icon={LockKeyhole}
          message={t('noPermission.body')}
          action={<Link to="/" className={buttonVariants({ variant: 'secondary' })}>{t('noPermission.back')}</Link>}
        />
      </Panel>
    </div>
  )
}

export function NotFoundPage() {
  const { t } = useTranslation()
  return (
    <div className="space-y-6">
      <PageHeader title={t('notFound.title')} />
      <Link to="/" className={buttonVariants({ variant: 'secondary' })}>{t('notFound.back')}</Link>
    </div>
  )
}
