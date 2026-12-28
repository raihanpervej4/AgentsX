import dotenv from 'dotenv';
import path from 'path';
import fs from 'fs';

dotenv.config();

export const config = {
  port: Number(process.env.PORT || 8787),
  host: process.env.HOST || '127.0.0.1',
  authRequired: process.env.AUTH_REQUIRED !== 'false',
  backendApiToken: process.env.BACKEND_API_TOKEN || '',
  corsOrigin: process.env.CORS_ORIGIN || '*',
  geminiApiKey: process.env.GEMINI_API_KEY || '',
  githubClientId: process.env.GITHUB_CLIENT_ID || '',
  githubClientSecret: process.env.GITHUB_CLIENT_SECRET || '',
  workspaceRoot: path.resolve(process.env.WORKSPACE_ROOT || './data/workspaces'),
  artifactsRoot: path.resolve(process.env.ARTIFACTS_ROOT || './data/artifacts'),
  execTimeoutMs: Number(process.env.EXEC_TIMEOUT_MS || 60_000),
  buildTimeoutMs: Number(process.env.BUILD_TIMEOUT_MS || 600_000),
  executionMode: process.env.EXECUTION_MODE || 'sandboxed-local',
  androidHome: process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT || ''
};

fs.mkdirSync(config.workspaceRoot, { recursive: true });
fs.mkdirSync(config.artifactsRoot, { recursive: true });

export function isAndroidSdkAvailable(): boolean {
  if (!config.androidHome) return false;
  return fs.existsSync(path.join(config.androidHome, 'platforms'));
}
