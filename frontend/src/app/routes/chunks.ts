import type { ReactElement } from 'react'

/** A screen's file could not be loaded: no connection, or a new version of the app replaced the files. */
export class ScreenLoadError extends Error {}

export async function loadScreen<M>(load: () => Promise<M>): Promise<M> {
  try {
    return await load()
  } catch (cause) {
    throw new ScreenLoadError('Screen file could not be loaded', { cause })
  }
}

/**
 * A route whose screen is downloaded when it is first opened, so the first visit does not load every
 * screen. The service worker fetches the rest in the background, so an installed app also works offline.
 */
export function screen<M>(load: () => Promise<M>, show: (module: M) => ReactElement) {
  return { lazy: async () => ({ element: show(await loadScreen(load)) }) }
}

const RELOADED_KEY = 'mandi.screen-reload'
const ONCE_PER_MS = 60_000

/**
 * After a new version is published an open tab asks for files that are gone; loading the page again gets the
 * new ones. True at most once a minute, so a file that is really missing cannot reload for ever.
 */
export function mayReloadForNewVersion(error: unknown, now = Date.now()): boolean {
  if (!(error instanceof ScreenLoadError) || !navigator.onLine) return false
  try {
    if (now - Number(sessionStorage.getItem(RELOADED_KEY) ?? 0) < ONCE_PER_MS) return false
    sessionStorage.setItem(RELOADED_KEY, String(now))
    return true
  } catch {
    return false // storage blocked: the person can still press Reload
  }
}
