import { spawn, ChildProcess } from 'child_process';
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';
import { config } from './config';
import { sanitizeId, validateCommand } from './security';

const activeTasks = new Map<string, ChildProcess>();

export interface ExecResult {
  taskId: string;
  stdout: string;
  stderr: string;
  exitCode: number | null;
}

export async function runSandboxedCommand(projectId: string, command: string): Promise<ExecResult> {
  const check = validateCommand(command);
  if (!check.ok) {
    return { taskId: '', stdout: '', stderr: check.reason || 'Blocked', exitCode: 126 };
  }

  const parts = command.trim().split(/\s+/);
  const cmd = parts[0];
  const args = parts.slice(1);
  const cwd = path.join(config.workspaceRoot, sanitizeId(projectId));
  fs.mkdirSync(cwd, { recursive: true });

  const taskId = crypto.randomUUID();
  return new Promise((resolve) => {
    let stdout = '';
    let stderr = '';
    const maxBytes = 200_000;

    const child = spawn(cmd, args, {
      cwd,
      shell: false,
      env: {
        PATH: process.env.PATH || '',
        HOME: cwd,
        ANDROID_HOME: config.androidHome
      }
    });
    activeTasks.set(taskId, child);

    const timer = setTimeout(() => {
      stderr += '\n[TIMEOUT] Process terminated after exceeding time limit.';
      child.kill('SIGKILL');
    }, config.execTimeoutMs);

    child.stdout.on('data', (chunk) => {
      if (stdout.length < maxBytes) stdout += chunk.toString('utf8');
    });
    child.stderr.on('data', (chunk) => {
      if (stderr.length < maxBytes) stderr += chunk.toString('utf8');
    });

    child.on('error', (err) => {
      clearTimeout(timer);
      activeTasks.delete(taskId);
      resolve({ taskId, stdout, stderr: err.message, exitCode: 1 });
    });

    child.on('close', (code) => {
      clearTimeout(timer);
      activeTasks.delete(taskId);
      resolve({ taskId, stdout, stderr, exitCode: code });
    });
  });
}

export function stopTask(taskId: string): boolean {
  const child = activeTasks.get(taskId);
  if (!child) return false;
  child.kill('SIGTERM');
  setTimeout(() => child.kill('SIGKILL'), 1500).unref();
  activeTasks.delete(taskId);
  return true;
}
