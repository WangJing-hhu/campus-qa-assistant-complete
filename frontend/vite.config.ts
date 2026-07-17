import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // 本地开发时将 /api 转发到 Spring Boot 后端。
    proxy: {
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
    },
  },
  build: {
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'react', test: /node_modules[\\/]react|react-dom|react-router-dom/ },
            { name: 'antd', test: /node_modules[\\/]antd|@ant-design/ },
          ],
        },
      },
    },
  },
})
