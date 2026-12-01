import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

// A PWA fica em /motorista/ e fala com o core-api no mesmo endereço (/v1), sem CORS:
// em desenvolvimento pelo proxy do Vite; no compose e em produção pelo nginx.
export default defineConfig({
  base: '/motorista/',
  plugins: [
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      injectRegister: 'auto',
      includeAssets: ['icon.svg', 'apple-touch-icon.png'],
      manifest: {
        name: 'Boleia Motorista',
        short_name: 'Boleia',
        description: 'Paradas da viagem e baixa das entregas, mesmo sem sinal.',
        lang: 'pt-BR',
        start_url: '/motorista/',
        scope: '/motorista/',
        display: 'standalone',
        orientation: 'portrait',
        background_color: '#0f172a',
        theme_color: '#0f172a',
        icons: [
          { src: 'icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        // Só a casca do app vai para o cache. A API nunca: os dados da viagem ficam no IndexedDB.
        globPatterns: ['**/*.{js,css,html,svg,png,webmanifest}'],
        navigateFallback: '/motorista/index.html',
        navigateFallbackDenylist: [/^\/v1\//],
      },
    }),
  ],
  server: {
    port: 5173,
    proxy: { '/v1': 'http://localhost:8080' },
  },
  test: {
    environment: 'node',
    setupFiles: ['fake-indexeddb/auto'],
  },
});
