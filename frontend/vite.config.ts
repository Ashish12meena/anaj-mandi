import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    // Installable app + offline support (offline purchase calculator, PRD 9.10).
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.ico', 'favicon.svg', 'apple-touch-icon.png'],
      manifest: {
        name: 'Mandi - Grain Trading',
        short_name: 'Mandi',
        description: 'Grain trading and mandi firm management',
        lang: 'en',
        theme_color: '#176b45',
        background_color: '#ffffff',
        display: 'standalone',
        start_url: '/',
        icons: [
          { src: '/favicon.svg', sizes: 'any', type: 'image/svg+xml' },
          { src: '/pwa-192x192.png', sizes: '192x192', type: 'image/png' },
          { src: '/pwa-512x512.png', sizes: '512x512', type: 'image/png' },
          // Full-bleed green with the sprig inside the safe zone, so Android's round/squircle crop never cuts it.
          { src: '/pwa-maskable-512x512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        // Never cache API calls in the service worker; data comes live from the server.
        navigateFallbackDenylist: [/^\/api\//, /^\/actuator\//, /^\/v3\//],
      },
    }),
  ],
  build: {
    rolldownOptions: {
      output: {
        // React in a file of its own: it rarely changes, so a new version of the app does not download it again.
        codeSplitting: { groups: [{ name: 'react', test: /node_modules[\\/](react|react-dom|react-router|scheduler)[\\/]/ }] },
      },
    },
  },
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    port: 5173,
    // The backend runs on :8080. Proxying keeps app and API on one address,
    // as in production (app.<domain> and app.<domain>/api), so no CORS is needed.
    proxy: {
      '/api': 'http://localhost:8080',
      '/actuator': 'http://localhost:8080',
      '/v3/api-docs': 'http://localhost:8080',
    },
  },
})
