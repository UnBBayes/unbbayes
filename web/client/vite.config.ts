/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The editor of the web platform (docs/design/web-platform.md, D6). In development, `npm run dev`
// proxies the service's paths to a server started with `mvn spring-boot:run` in web/server.
const service = process.env.UNBBAYES_SERVICE ?? 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': service,
      '/ws': { target: service, ws: true },
      '/actuator': service,
      '/v3': service,
      '/auth': service,
      '/account/link': service,
      '/privacy': service,
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: true,
  },
  test: {
    environment: 'jsdom',
    globals: true,
  },
});
