import { defineConfig } from "@playwright/test";

// Testes ponta a ponta da interface no navegador, com o backend simulado (src/api/mock.ts).
export default defineConfig({
  testDir: "e2e",
  timeout: 30_000,
  use: { baseURL: "http://localhost:1420", trace: "off", viewport: { width: 1200, height: 760 } },
  webServer: {
    command: "pnpm exec vite --port 1420 --strictPort",
    url: "http://localhost:1420",
    reuseExistingServer: !process.env.CI,
    timeout: 60_000,
  },
});
