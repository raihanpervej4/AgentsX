import path from 'path';
import AdmZip from 'adm-zip';

const ALLOWED_COMMAND_PREFIXES = new Set([
  'ls', 'cat', 'pwd', 'echo', 'grep', 'find', 'head', 'tail', 'wc',
  'git', 'node', 'npm', 'pnpm', 'npx', 'python', 'python3',
  'java', 'javac', 'gradle', './gradlew'
]);

const FORBIDDEN_PATTERNS = [
  /;\s*rm\s+-rf\s+\//i,
  /\bsudo\b/i,
  /\bchmod\s+777\s+\//i,
  /\bcurl\b.*\|\s*(sh|bash)/i,
  /\bwget\b.*\|\s*(sh|bash)/i,
  /\bdd\s+if=/i,
  /\bmkfs\b/i,
  /:\(\)\{\s*:\|:&\s*\};:/
];

export function sanitizeId(raw: string): string {
  const clean = raw.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 64);
  return clean || 'default';
}

export function resolveInside(root: string, rel: string): string {
  const canonicalRoot = path.resolve(root);
  const resolved = path.resolve(canonicalRoot, rel.replace(/^[/\\]+/, ''));
  if (resolved !== canonicalRoot && !resolved.startsWith(canonicalRoot + path.sep)) {
    throw new Error(`Security error: path traversal blocked (${rel})`);
  }
  return resolved;
}

export function validateCommand(command: string): { ok: boolean; reason?: string } {
  const trimmed = command.trim();
  if (!trimmed) return { ok: false, reason: 'Empty command.' };
  if (trimmed.length > 500) return { ok: false, reason: 'Command exceeds max length (500 chars).' };
  for (const pat of FORBIDDEN_PATTERNS) {
    if (pat.test(trimmed)) {
      return { ok: false, reason: 'Command blocked by security policy.' };
    }
  }
  if (/[;&|`$<>]/.test(trimmed)) {
    return { ok: false, reason: 'Shell chaining/redirection is disabled in sandbox mode. Run one command at a time.' };
  }
  const binary = trimmed.split(/\s+/)[0];
  if (!ALLOWED_COMMAND_PREFIXES.has(binary)) {
    return {
      ok: false,
      reason: `Command '${binary}' is not in the permitted allowlist (${Array.from(ALLOWED_COMMAND_PREFIXES).join(', ')}).`
    };
  }
  return { ok: true };
}

export function safeExtractZip(zipPath: string, destDir: string): void {
  const zip = new AdmZip(zipPath);
  const entries = zip.getEntries();
  if (entries.length > 5000) throw new Error('ZIP contains too many entries (>5000).');
  let totalSize = 0;
  for (const entry of entries) {
    totalSize += entry.header.size;
    if (totalSize > 250 * 1024 * 1024) {
      throw new Error('ZIP uncompressed size exceeds 250 MB safety limit.');
    }
    const target = resolveInside(destDir, entry.entryName);
    if (entry.isDirectory) continue;
    zip.extractEntryTo(entry, path.dirname(target), false, true, false, path.basename(target));
  }
}
