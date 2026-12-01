import { useSyncExternalStore } from 'react'

/** True while the CSS media query matches, e.g. useMediaQuery(PHONE). Updates when the window is resized or rotated. */
export function useMediaQuery(query: string): boolean {
  return useSyncExternalStore(
    (onChange) => {
      const list = window.matchMedia(query)
      list.addEventListener('change', onChange)
      return () => list.removeEventListener('change', onChange)
    },
    () => window.matchMedia(query).matches,
    () => false,
  )
}

/** Phones: below Tailwind's `md` breakpoint (docs/responsive.md). */
export const PHONE = '(max-width: 767.98px)'
