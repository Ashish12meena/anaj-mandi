import { useEffect } from 'react'
import { useTranslation } from 'react-i18next'
import { Header } from './components/Header'
import { Hero } from './components/Hero'
import { About, Benefits, Faq, Features, ProblemSolution, Steps } from './components/Sections'
import { ProductPreview } from './components/ProductPreview'
import { Contact } from './components/Contact'
import { Footer } from './components/Footer'

/**
 * Public home page for visitors who are not signed in (shown at / and /welcome).
 * Structure follows the landing page requirements: hero with the real product, problem and
 * solution, six core features, how it works, product tour, benefits, about and trust, FAQ,
 * contact / demo request, footer. No testimonials or usage numbers until genuine ones exist.
 *
 * It is the one place with a marketing look (larger type, cream sections, scroll-in motion),
 * using the app's colours plus the landing-only tokens in styles/index.css.
 */
export function LandingPage() {
  const { t, i18n } = useTranslation()

  // Tab title and search description in the page language; the app's own title comes back on leaving.
  useEffect(() => {
    const previousTitle = document.title
    document.title = t('landing.meta.title')
    let meta = document.querySelector<HTMLMetaElement>('meta[name="description"]')
    const created = !meta
    if (!meta) {
      meta = document.createElement('meta')
      meta.name = 'description'
      document.head.appendChild(meta)
    }
    const previousDescription = meta.content
    meta.content = t('landing.meta.description')
    return () => {
      document.title = previousTitle
      if (created) meta.remove()
      else meta.content = previousDescription
    }
  }, [t, i18n.language])

  return (
    <div className="landing-page min-h-screen bg-surface text-ink">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-md focus:bg-surface focus:px-3 focus:py-2 focus:shadow-float"
      >
        {t('landing.nav.skip')}
      </a>
      <Header />
      <main id="main">
        <Hero />
        <ProblemSolution />
        <Features />
        <Steps />
        <ProductPreview />
        <Benefits />
        <About />
        <Faq />
        <Contact />
      </main>
      <Footer />
    </div>
  )
}
