import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // Para probar desde la tablet por LAN (http://192.168.x.x:5173).
    host: true,
    proxy: {
      // Mismo origen en desarrollo: la cookie SESSION y el CSRF funcionan sin CORS.
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
