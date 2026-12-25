import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'e2e',
  use: {
    baseURL: 'http://localhost:5173',
    channel: 'chrome',
  },
  // Starts the API and the page, unless they are already running.
  webServer: [
    {
      command: 'mvn -f ../backend/pom.xml spring-boot:run',
      url: 'http://localhost:8080/api/products/search',
      reuseExistingServer: true,
      timeout: 180_000,
    },
    {
      command: 'npm run dev',
      url: 'http://localhost:5173',
      reuseExistingServer: true,
    },
  ],
})
