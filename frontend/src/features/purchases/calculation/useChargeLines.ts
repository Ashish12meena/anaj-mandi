import { useMemo, useState } from 'react'
import type { ChargeLineInput, ChargeLineResult, ChargeRule, ChargeTreatment } from './purchaseCalculation'

/**
 * The user's changes to charge lines (PRD 9.5): remove an automatic line, add an optional
 * configured charge, add a one-off line, override an amount with a reason. None of these change
 * the settings. Shared by New Purchase and the offline calculator so both behave identically
 * (PRD 9.10: same calculation, same inputs).
 */
export function useChargeLines<S extends { charges: ChargeRule[] }>(
  base: S,
  /** A saved draft's changes, to start from (read once). */
  initial?: { lines: ChargeLineInput[]; addedRuleIds: string[]; oneOffs: ChargeRule[] },
) {
  const [lines, setLines] = useState<ChargeLineInput[]>(initial?.lines ?? [])
  const [added, setAdded] = useState<string[]>(initial?.addedRuleIds ?? [])
  const [oneOffs, setOneOffs] = useState<ChargeRule[]>(initial?.oneOffs ?? [])

  const settings = useMemo<S>(() => ({ ...base, charges: [...base.charges, ...oneOffs] }), [base, oneOffs])

  const setLine = (ruleId: string, patch: Partial<ChargeLineInput>) => setLines((ls) =>
    ls.some((l) => l.ruleId === ruleId) ? ls.map((l) => (l.ruleId === ruleId ? { ...l, ...patch } : l)) : [...ls, { ruleId, ...patch }])
  const forget = (ruleId: string) => setLines((ls) => ls.filter((l) => l.ruleId !== ruleId))

  return {
    settings,
    lines,
    addedRuleIds: added,
    oneOffs,
    changed: lines.length > 0 || added.length > 0 || oneOffs.length > 0,
    optionalRules: base.charges.filter((c) => !c.autoApply && !added.includes(c.id)),
    addOptional: (ruleId: string) => setAdded((a) => [...a, ruleId]),
    addOneOff: (nameEn: string, amount: string, treatment: ChargeTreatment, expenseCategory?: string) =>
      setOneOffs((o) => [...o, { id: `one-off-${o.length + 1}-${Date.now()}`, nameEn, basis: 'fixed', rate: amount, treatment, autoApply: true, oneOff: true, expenseCategory }]),
    override: (ruleId: string, amount: string, reason: string) => setLine(ruleId, { overrideAmount: amount, overrideReason: reason, removed: false }),
    /** Automatic line: removed / restored (kept for audit). Optional or one-off line: taken off. */
    toggleRemove: (line: ChargeLineResult) => {
      const id = line.rule.id
      if (line.rule.oneOff) { setOneOffs((o) => o.filter((r) => r.id !== id)); forget(id); return }
      if (!line.rule.autoApply) { setAdded((a) => a.filter((x) => x !== id)); forget(id); return }
      setLine(id, { removed: !line.removed, overrideAmount: undefined, overrideReason: undefined })
    },
    reset: () => { setLines([]); setAdded([]); setOneOffs([]) },
  }
}
