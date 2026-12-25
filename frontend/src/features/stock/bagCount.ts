/** The most bags the server accepts. */
const MAX_BAGS = 10_000_000

/** Counted minus held (+ more bags, - fewer); null when what was typed is not a whole number of bags. */
export function bagDifference(counted: string, held: number): number | null {
  const typed = counted.trim()
  if (!/^\d+$/.test(typed) || Number(typed) > MAX_BAGS) return null
  return Number(typed) - held
}
