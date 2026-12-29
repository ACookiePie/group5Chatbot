import { defineConfig } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const frontendDir = path.dirname(fileURLToPath(import.meta.url))
const projectDir = path.resolve(frontendDir, '..')

export default defineConfig({
  testDir: './e2e',
  timeout: 45000,
  expect: {
    timeout: 8000,
  },
  fullyParallel: false,
  workers: 1,
  reporter: 'list',
  use: {
    baseURL: 'http://127.0.0.1:5173',
    channel: 'msedge',
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  webServer: [
    {
      command: process.platform === 'win32'
        ? '.\\mvnw.cmd -Dspring-boot.run.testClasspath=all spring-boot:run'
        : './mvnw -Dspring-boot.run.testClasspath=all spring-boot:run',
      cwd: path.join(projectDir, 'chatbot'),
      env: {
        ...process.env,
        SPRING_PROFILES_ACTIVE: 'e2e',
      },
      url: 'http://127.0.0.1:8080/api/health',
      reuseExistingServer: true,
      timeout: 120000,
    },
    {
      command: 'pnpm dev --host 127.0.0.1',
      cwd: frontendDir,
      url: 'http://127.0.0.1:5173/login',
      reuseExistingServer: true,
      timeout: 60000,
    },
  ],
})
