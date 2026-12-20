import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  base: './',
  server: { port: 5173, proxy: { '/api': process.env.API_PROXY_TARGET || 'http://localhost:8080' } },
  test: { include: ['src/**/*.test.ts'], environment: 'node' },
})
