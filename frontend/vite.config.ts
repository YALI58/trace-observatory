import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
const proxy = { '/api': { target: 'http://127.0.0.1:9400', changeOrigin: true } }
export default defineConfig({ plugins: [react()], server: { port: 5174, proxy }, preview: { port: 4273, proxy } })
