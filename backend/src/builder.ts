import { spawn } from 'child_process';
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';
import { config, isAndroidSdkAvailable } from './config';
import { safeExtractZip, sanitizeId } from './security';

export type BuildState =
  | 'QUEUED'
  | 'VALIDATING'
  | 'BUILDING'
  | 'ANALYZING_ERRORS'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'CANCELLED';

export interface BuildJobRecord {
  jobId: string;
  projectId: string;
  target: string;
  status: BuildState;
  progress: number;
  logs: string;
  errorSummary?: string;
  artifactUrl?: string;
  artifactFile?: string;
}

const jobs = new Map<string, BuildJobRecord>();

export function getBuildJob(jobId: string): BuildJobRecord | undefined {
  return jobs.get(jobId);
}

export function submitAndroidBuild(projectId: string, zipPath: string, target: string): BuildJobRecord {
  const jobId = crypto.randomUUID();
  const job: BuildJobRecord = {
    jobId,
    projectId: sanitizeId(projectId),
    target,
    status: 'QUEUED',
    progress: 5,
    logs: `[${new Date().toISOString()}] Build job queued (${target}).\n`
  };
  jobs.set(jobId, job);

  void executeBuildAsync(job, zipPath);
  return job;
}

async function executeBuildAsync(job: BuildJobRecord, zipPath: string): Promise<void> {
  const workDir = path.join(config.workspaceRoot, `build-${job.jobId}`);
  try {
    job.status = 'VALIDATING';
    job.progress = 15;
    job.logs += 'Extracting uploaded project ZIP safely...\n';
    fs.mkdirSync(workDir, { recursive: true });
    safeExtractZip(zipPath, workDir);
    fs.unlinkSync(zipPath);

    const hasGradle =
      fs.existsSync(path.join(workDir, 'build.gradle.kts')) ||
      fs.existsSync(path.join(workDir, 'build.gradle'));
    const hasManifest = fs.existsSync(path.join(workDir, 'app/src/main/AndroidManifest.xml'));

    if (!hasGradle || !hasManifest) {
      job.status = 'FAILED';
      job.progress = 100;
      job.errorSummary = 'Invalid Android project structure: missing build.gradle(.kts) or app/src/main/AndroidManifest.xml';
      job.logs += `ERROR: ${job.errorSummary}\n`;
      return;
    }

    if (!isAndroidSdkAvailable()) {
      job.status = 'FAILED';
      job.progress = 100;
      job.errorSummary = 'Android SDK is not configured on this backend (ANDROID_HOME missing). Deploy using cloud-build/docker-compose.yml.';
      job.logs += `ERROR: ${job.errorSummary}\n`;
      return;
    }

    job.status = 'BUILDING';
    job.progress = 35;
    const gradleTask = job.target === 'aab' ? 'bundleRelease' : job.target === 'release-apk' ? 'assembleRelease' : 'assembleDebug';
    const gradleCmd = fs.existsSync(path.join(workDir, 'gradlew')) ? './gradlew' : 'gradle';
    job.logs += `Running ${gradleCmd} ${gradleTask} --no-daemon...\n`;

    const exitCode = await new Promise<number | null>((resolve) => {
      const child = spawn(gradleCmd, [gradleTask, '--no-daemon'], {
        cwd: workDir,
        shell: false,
        env: { ...process.env, ANDROID_HOME: config.androidHome }
      });
      const timer = setTimeout(() => {
        job.logs += '\n[TIMEOUT] Build exceeded time limit.\n';
        child.kill('SIGKILL');
      }, config.buildTimeoutMs);

      child.stdout.on('data', (c) => {
        job.logs += c.toString('utf8');
        if (job.progress < 88) job.progress += 2;
      });
      child.stderr.on('data', (c) => {
        job.logs += c.toString('utf8');
      });
      child.on('error', (err) => {
        clearTimeout(timer);
        job.logs += `\nSpawn error: ${err.message}\n`;
        resolve(1);
      });
      child.on('close', (code) => {
        clearTimeout(timer);
        resolve(code);
      });
    });

    if (exitCode !== 0) {
      job.status = 'FAILED';
      job.progress = 100;
      const errLine = job.logs.split('\n').find((l) => /^e:|FAILURE:|ERROR:/i.test(l.trim()));
      job.errorSummary = errLine || `Gradle exited with code ${exitCode}`;
      return;
    }

    const expectedRel =
      job.target === 'aab'
        ? 'app/build/outputs/bundle/release/app-release.aab'
        : job.target === 'release-apk'
        ? 'app/build/outputs/apk/release/app-release.apk'
        : 'app/build/outputs/apk/debug/app-debug.apk';
    const builtPath = path.join(workDir, expectedRel);
    if (!fs.existsSync(builtPath)) {
      job.status = 'FAILED';
      job.progress = 100;
      job.errorSummary = `Build succeeded but artifact not found at ${expectedRel}`;
      return;
    }

    const ext = path.extname(builtPath);
    const savedArtifact = path.join(config.artifactsRoot, `${job.jobId}${ext}`);
    fs.copyFileSync(builtPath, savedArtifact);
    job.artifactFile = savedArtifact;
    job.artifactUrl = `/api/build/${job.jobId}/artifact`;
    job.status = 'SUCCEEDED';
    job.progress = 100;
    job.logs += `\nSUCCESS: Artifact ready for download (${path.basename(savedArtifact)}).\n`;
  } catch (err: any) {
    job.status = 'FAILED';
    job.progress = 100;
    job.errorSummary = err?.message || 'Unexpected build error';
    job.logs += `\nEXCEPTION: ${job.errorSummary}\n`;
  }
}
