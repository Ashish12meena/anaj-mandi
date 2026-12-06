/**
 * Which mode the app runs in.
 *
 * - `npm run dev` (Vite mode "development"): sign-in, sign-up, forgotten password, firm creation
 *   and the firm switcher use the real backend on :8080. The other screens still show sample
 *   data until their endpoints exist.
 * - The hosted design preview (`npm run build`, mode "production") and `npm run dev:demo`
 *   (mode "demo"): everything is sample data in the browser, with the demo account. Nothing is
 *   sent anywhere.
 *
 * `VITE_USE_BACKEND=true|false` in the environment overrides this either way.
 */
const override = import.meta.env.VITE_USE_BACKEND as string | undefined
export const USE_BACKEND = override !== undefined ? override === 'true' : import.meta.env.MODE === 'development'
