import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider } from 'react-router'
import { Toaster } from 'sonner'
import '@fontsource-variable/inter'
import '@fontsource/noto-sans-devanagari/400.css'
import '@fontsource/noto-sans-devanagari/500.css'
import '@fontsource/noto-sans-devanagari/600.css'
import '@/styles/index.css'
import { loadLanguage, savedLanguage } from '@/i18n'
import { queryClient } from '@/app/providers/queryClient'
import { router } from '@/app/routes/router'
import { TooltipProvider } from '@/components/ui/tooltip'

const root = document.getElementById('root')!
const start = () => createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <TooltipProvider delayDuration={300}>
        <RouterProvider router={router} />
        {/* Guideline 5.8: concise, non-blocking; never the only place a critical error is shown. */}
        <Toaster position="bottom-right" richColors closeButton />
      </TooltipProvider>
    </QueryClientProvider>
  </StrictMode>,
)

loadLanguage(savedLanguage()).then(start, () => {
  // No texts at all yet, so this one sentence is in both languages.
  root.textContent = 'Could not load the app. Check the internet connection and reload the page. / ऐप लोड नहीं हुआ। इंटरनेट कनेक्शन जाँचें और पेज दोबारा लोड करें।'
})
