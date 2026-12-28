import express, { Request, Response, NextFunction } from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import multer from 'multer';
import fs from 'fs';
import path from 'path';
import AdmZip from 'adm-zip';
import { config, isAndroidSdkAvailable } from './config';
import { runSandboxedCommand, stopTask } from './sandbox';
import { getBuildJob, submitAndroidBuild } from './builder';

const app = express();
app.use(helmet());
app.use(cors({ origin: config.corsOrigin === '*' ? true : config.corsOrigin }));
app.use(express.json({ limit: '4mb' }));
app.use(rateLimit({ windowMs: 60_000, max: 120, standardHeaders: true, legacyHeaders: false }));

const upload = multer({
  dest: path.join(config.workspaceRoot, '_uploads'),
  limits: { fileSize: 100 * 1024 * 1024 }
});

function requireAuth(req: Request, res: Response, next: NextFunction): void {
  if (!config.authRequired) return next();
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7).trim() : '';
  if (!token) {
    res.status(401).json({ error: 'Authentication required (missing Bearer token).' });
    return;
  }
  if (config.backendApiToken && token === config.backendApiToken) {
    return next();
  }
  // Note: For production Firebase Auth ID tokens, verify with firebase-admin SDK.
  res.status(403).json({ error: 'Invalid backend token. Configure BACKEND_API_TOKEN or Firebase Admin verification.' });
}

app.get('/api/health', (_req, res) => {
  res.json({
    ok: true,
    service: 'raihan-ai-agent-backend',
    executionMode: config.executionMode,
    androidSdkAvailable: isAndroidSdkAvailable(),
    geminiProxyConfigured: Boolean(config.geminiApiKey),
    githubOAuthConfigured: Boolean(config.githubClientId && config.githubClientSecret)
  });
});

// Optional secure Gemini proxy so production API keys stay server-side.
app.post('/api/gemini/:action', requireAuth, async (req, res) => {
  if (!config.geminiApiKey) {
    res.status(503).json({ error: 'Server GEMINI_API_KEY is not configured.' });
    return;
  }
  const model = String(req.query.model || 'gemini-2.5-flash').replace(/[^a-zA-Z0-9._-]/g, '');
  const isStream = req.params.action === 'stream';
  const endpoint = isStream
    ? `https://generativelanguage.googleapis.com/v1beta/models/${model}:streamGenerateContent?alt=sse&key=${config.geminiApiKey}`
    : `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${config.geminiApiKey}`;

  try {
    const upstream = await fetch(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(req.body)
    });
    res.status(upstream.status);
    if (isStream) {
      res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
      if (!upstream.body) {
        res.end();
        return;
      }
      const reader = upstream.body.getReader();
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        res.write(Buffer.from(value));
      }
      res.end();
    } else {
      const text = await upstream.text();
      res.setHeader('Content-Type', 'application/json').send(text);
    }
  } catch (err: any) {
    res.status(502).json({ error: err?.message || 'Gemini proxy request failed' });
  }
});

// Isolated terminal endpoints
app.post('/api/terminal/exec', requireAuth, async (req, res) => {
  const projectId = String(req.body?.projectId || 'default');
  const command = String(req.body?.command || '');
  const result = await runSandboxedCommand(projectId, command);
  res.json(result);
});

app.post('/api/terminal/stop', requireAuth, (req, res) => {
  const taskId = String(req.body?.taskId || '');
  const stopped = stopTask(taskId);
  res.json({ ok: stopped, message: stopped ? 'Task stopped.' : 'Task not found or already finished.' });
});

// Cloud Android APK/AAB build endpoints
app.post('/api/build/android', requireAuth, upload.single('projectZip'), (req, res) => {
  if (!req.file) {
    res.status(400).json({ error: 'Missing projectZip upload.' });
    return;
  }
  const projectId = String(req.body?.projectId || 'default');
  const target = String(req.body?.target || 'debug-apk');
  const job = submitAndroidBuild(projectId, req.file.path, target);
  res.status(202).json(job);
});

app.get('/api/build/:jobId', requireAuth, (req, res) => {
  const job = getBuildJob(String(req.params.jobId));
  if (!job) {
    res.status(404).json({ error: 'Build job not found.' });
    return;
  }
  res.json(job);
});

app.get('/api/build/:jobId/artifact', requireAuth, (req, res) => {
  const job = getBuildJob(String(req.params.jobId));
  if (!job || !job.artifactFile || !fs.existsSync(job.artifactFile)) {
    res.status(404).json({ error: 'Artifact not available.' });
    return;
  }
  res.download(job.artifactFile);
});

// GitHub OAuth code exchange
app.post('/api/github/oauth/exchange', requireAuth, async (req, res) => {
  if (!config.githubClientId || !config.githubClientSecret) {
    res.status(503).json({ error: 'GITHUB_CLIENT_ID / GITHUB_CLIENT_SECRET are not configured on backend.' });
    return;
  }
  const code = String(req.body?.code || '').trim();
  if (!code) {
    res.status(400).json({ error: 'Missing OAuth code.' });
    return;
  }
  try {
    const tokenRes = await fetch('https://github.com/login/oauth/access_token', {
      method: 'POST',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        client_id: config.githubClientId,
        client_secret: config.githubClientSecret,
        code
      })
    });
    const tokenJson: any = await tokenRes.json();
    if (!tokenJson.access_token) {
      res.status(400).json({ error: tokenJson.error_description || 'GitHub token exchange failed.' });
      return;
    }
    const userRes = await fetch('https://api.github.com/user', {
      headers: { Authorization: `Bearer ${tokenJson.access_token}`, 'User-Agent': 'raihan-ai-agent' }
    });
    const userJson: any = await userRes.json();
    res.json({
      accessToken: tokenJson.access_token,
      username: userJson.login || '',
      avatarUrl: userJson.avatar_url || null
    });
  } catch (err: any) {
    res.status(500).json({ error: err?.message || 'GitHub OAuth error' });
  }
});

// Create GitHub repo and commit uploaded project ZIP files via GitHub REST API
app.post('/api/github/push-zip', requireAuth, upload.single('projectZip'), async (req, res) => {
  const ghToken = String(req.headers['x-github-token'] || '').trim();
  if (!ghToken) {
    res.status(401).json({ error: 'Missing X-GitHub-Token header. Connect GitHub in Settings.' });
    return;
  }
  if (!req.file) {
    res.status(400).json({ error: 'Missing projectZip upload.' });
    return;
  }
  const repoName = String(req.body?.repoName || 'raihan-project').replace(/[^a-zA-Z0-9._-]/g, '-');
  const description = String(req.body?.description || 'Created with RAIHAN AI AGENT');
  const isPrivate = String(req.body?.private) === 'true';
  const commitMessage = String(req.body?.commitMessage || 'Initial commit from RAIHAN AI AGENT');

  try {
    const createRes = await fetch('https://api.github.com/user/repos', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${ghToken}`,
        Accept: 'application/vnd.github+json',
        'Content-Type': 'application/json',
        'User-Agent': 'raihan-ai-agent'
      },
      body: JSON.stringify({ name: repoName, description, private: isPrivate, auto_init: false })
    });
    const repoJson: any = await createRes.json();
    if (!createRes.ok) {
      res.status(createRes.status).json({ error: repoJson.message || 'Failed to create repository.' });
      return;
    }
    const owner = repoJson.owner.login;
    const zip = new AdmZip(req.file.path);
    const entries = zip.getEntries().filter((e) => !e.isDirectory).slice(0, 100);
    for (const entry of entries) {
      const contentB64 = entry.getData().toString('base64');
      await fetch(`https://api.github.com/repos/${owner}/${repoName}/contents/${encodeURIComponent(entry.entryName)}`, {
        method: 'PUT',
        headers: {
          Authorization: `Bearer ${ghToken}`,
          Accept: 'application/vnd.github+json',
          'Content-Type': 'application/json',
          'User-Agent': 'raihan-ai-agent'
        },
        body: JSON.stringify({ message: commitMessage, content: contentB64 })
      });
    }
    res.json({
      ok: true,
      message: `Created ${repoName} and uploaded ${entries.length} file(s).`,
      repoUrl: repoJson.html_url
    });
  } catch (err: any) {
    res.status(500).json({ error: err?.message || 'GitHub push failed' });
  } finally {
    fs.unlink(req.file.path, () => {});
  }
});

app.listen(config.port, config.host, () => {
  console.log(`RAIHAN AI AGENT backend listening at http://${config.host}:${config.port}`);
  console.log(`Android SDK available: ${isAndroidSdkAvailable()}`);
});
