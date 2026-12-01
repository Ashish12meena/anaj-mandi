import { clsx, type ClassValue } from 'clsx'
import { extendTailwindMerge } from 'tailwind-merge'

// Our custom font sizes (styles/index.css) must be known as sizes, otherwise
// `text-label` would be mistaken for a colour and dropped next to `text-ink`.
const twMerge = extendTailwindMerge({
  extend: { theme: { text: ['label', 'kpi'] } },
})

/** Joins class names; later Tailwind classes win over earlier ones. */
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}
