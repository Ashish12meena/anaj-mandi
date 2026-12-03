import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Mail, MapPin, MessageCircle, Phone, type LucideIcon } from 'lucide-react'
import { normaliseMobile } from '@/mocks/authStore'
import { siteContact } from '../siteContact'

/** True once the element has scrolled into view (then stays true). */
export function useInView<T extends Element>() {
  const ref = useRef<T>(null)
  const [inView, setInView] = useState(() => typeof IntersectionObserver === 'undefined')
  useEffect(() => {
    const el = ref.current
    if (!el || inView) return
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setInView(true)
          observer.disconnect()
        }
      },
      { rootMargin: '0px 0px -8% 0px', threshold: 0.12 },
    )
    observer.observe(el)
    return () => observer.disconnect()
  }, [inView])
  return [ref, inView] as const
}

/** True when the page has been scrolled down a little (the header gets its border and shadow). */
export function useScrolled(offset = 8) {
  const [scrolled, setScrolled] = useState(false)
  useEffect(() => {
    const update = () => setScrolled(window.scrollY > offset)
    update()
    window.addEventListener('scroll', update, { passive: true })
    return () => window.removeEventListener('scroll', update)
  }, [offset])
  return scrolled
}

/**
 * Real screenshots of the app (sample data), one set per language, in public/landing/<lang>/.
 * Desktop shots are 1600 × 1000, the phone shot 585 × 1266. To refresh them, see docs/README.md (round 7).
 */
export type ScreenName = 'dashboard' | 'purchase' | 'farmers' | 'sales' | 'stock' | 'overview'

export function useScreenSrc() {
  const { i18n } = useTranslation()
  const lang = i18n.language === 'hi' ? 'hi' : 'en'
  return (name: ScreenName | 'phone-dashboard') => `/landing/${lang}/${name}.webp`
}

const toIndian = (mobile: string) => {
  const m = normaliseMobile(mobile)
  return m.length === 10 ? `+91 ${m.slice(0, 5)} ${m.slice(5)}` : mobile
}

/** The contact channels that have been filled in (siteContact.ts); empty ones are not shown. */
export function useContactChannels() {
  const { t } = useTranslation()
  const channels: { key: string; icon: LucideIcon; label: string; value: string; href: string }[] = []
  if (siteContact.phone) channels.push({ key: 'phone', icon: Phone, label: t('landing.contact.channels.phone'), value: toIndian(siteContact.phone), href: `tel:+91${normaliseMobile(siteContact.phone)}` })
  if (siteContact.whatsapp) channels.push({ key: 'whatsapp', icon: MessageCircle, label: t('landing.contact.channels.whatsapp'), value: toIndian(siteContact.whatsapp), href: `https://wa.me/91${normaliseMobile(siteContact.whatsapp)}` })
  if (siteContact.email) channels.push({ key: 'email', icon: Mail, label: t('landing.contact.channels.email'), value: siteContact.email, href: `mailto:${siteContact.email}` })
  if (siteContact.address) channels.push({ key: 'address', icon: MapPin, label: t('landing.contact.channels.address'), value: siteContact.address, href: '' })
  return channels
}
