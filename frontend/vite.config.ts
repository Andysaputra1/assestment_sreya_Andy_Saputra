import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const backend = process.env.BACKEND_URL ?? 'http://127.0.0.1:8081'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    watch: { usePolling: process.env.USE_POLLING === 'true' },
    proxy: {
      '/api': backend,
      '/actuator/health': backend,
    },
  },
})
