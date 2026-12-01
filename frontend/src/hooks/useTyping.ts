import { useEffect, useState } from 'react'

const TEXT_INPUT = 'input:not([type=checkbox]):not([type=radio]):not([type=button]):not([type=submit]), select, textarea'

/**
 * True while a text field has focus. On phones the on-screen keyboard is then open, so bars fixed to the
 * bottom of the screen hide themselves instead of covering the field being typed in (docs/responsive.md).
 */
export function useTyping(): boolean {
  const [typing, setTyping] = useState(false)
  useEffect(() => {
    const update = () => setTyping(document.activeElement instanceof Element && document.activeElement.matches(TEXT_INPUT))
    // focusout fires before the next element gains focus; wait a tick so moving between fields does not flicker.
    const onOut = () => setTimeout(update, 0)
    document.addEventListener('focusin', update)
    document.addEventListener('focusout', onOut)
    return () => { document.removeEventListener('focusin', update); document.removeEventListener('focusout', onOut) }
  }, [])
  return typing
}
