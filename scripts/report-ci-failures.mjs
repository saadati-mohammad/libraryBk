#!/usr/bin/env node
/**
 * scripts/report-ci-failures.mjs — CI failure observability.
 *
 * Mirrors the frontend's approach: never throws, always exits 0.
 * - javac/Spring compile errors from ci-logs/*.log  -> ::error file=,line=,title=Build
 * - surefire/failsafe JUnit XML (target/{surefire,failsafe}-reports/*.xml)
 *     -> one ::error per failed <testcase> (line from stack frame else 1)
 * - Redacts JWT-looking strings and Authorization headers, bounds messages,
 *   dedupes, and caps at ~40 annotations.
 * - Appends the same list to $GITHUB_STEP_SUMMARY as markdown bullets (best effort).
 *
 * Usage: node scripts/report-ci-failures.mjs [logsDir]   (default: ci-logs)
 */
import fs from 'node:fs';
import path from 'node:path';

const LOGS_DIR = process.argv[2] || 'ci-logs';
const MAX_ANNOTATIONS = 40;
const MAX_MSG = 300;

// ---------- helpers ----------
function redact(s) {
  return String(s)
    // JWT (three base64url segments)
    .replace(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/g, '[REDACTED-JWT]')
    // Authorization headers / tokens
    .replace(/(Bearer|Basic|Token)\s+[A-Za-z0-9._\-]+/gi, (m) => m.split(/\s+/)[0] + ' [REDACTED-TOKEN]')
    // email-like secrets (optional)
    .replace(/([A-Za-z0-9_.-]+@[A-Za-z0-9_.-]+\.[A-Za-z0-9_.-]+)/g, '[REDACTED-EMAIL]');
}

// GitHub workflow-command args: escape %, and separators that would break the command.
function escapeArg(s) {
  return String(s)
    .replace(/%/g, '%25')
    .replace(/\r/g, '%0D')
    .replace(/\n/g, '%0A')
    .replace(/,/g, '%2C')
    .replace(/:/g, '%3A')
    .replace(/=/g, '%3D');
}
function escapeMsg(s) {
  return String(s)
    .replace(/%/g, '%25')
    .replace(/\r/g, '%0D')
    .replace(/\n/g, '%0A');
}
function unwrap(s) {
  return String(s)
    .replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&#39;/g, "'")
    .replace(/&#34;/g, '"').replace(/&lt;/g, '<').replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&');
}
function bound(s) { s = unwrap(s); if (s.length > MAX_MSG) s = s.slice(0, MAX_MSG - 1) + '…'; return redact(s); }
function isSpringLog(file) {
  return /\.log$/.test(file);
}

// ---------- collect annotations ----------
const annotations = [];
const seen = new Set();
function add(a) {
  if (annotations.length >= MAX_ANNOTATIONS) return;
  const key = `${a.file}|${a.line}|${a.title}|${a.msg}`;
  if (seen.has(key)) return;
  seen.add(key);
  annotations.push(a);
}

function parseCompileLine(line) {
  const trimmed = line.trim();
  if (!trimmed) return null;
  // strip Maven/Spring prefixes
  const cleaned = trimmed.replace(/^\[?(?:ERROR|WARN(?:ING)?|INFO|DEBUG|TRACE|BUILD)\]?\s*/i, '').trim();
  // Maven javac: "/path/Foo.java:[42,14] cannot find symbol"
  let m = cleaned.match(/^([A-Za-z0-9_./\\\-]+\.(?:java|kt|scala|js|ts|xml)):\[(\d+)(?:,\d+)?\]\s+(.*)$/i);
  if (m) {
    const msg = m[3].replace(/^error:\s*/i, '').trim();
    if (msg) return { file: m[1], line: Number(m[2]) || 1, title: 'Build', msg };
  }
  // javac error: "path/Foo.java:42: error: message" / "path/Foo.java:42:5: error: message"
  m = cleaned.match(/^([A-Za-z0-9_./\\\-]+\.(?:java|kt|scala|js|ts|xml)):(\d+)(?::(\d+))?:\s*error:\s*(.*)$/i);
  if (m) {
    const msg = m[4].replace(/^error:\s*/i, '').trim();
    if (msg) return { file: m[1], line: Number(m[2]) || 1, title: 'Build', msg };
  }
  // javac "path:[42] error: message"
  m = cleaned.match(/^([A-Za-z0-9_./\\\-]+\.(?:java|kt|scala|js|ts|xml)):\[(\d+)\]?:\s*error:\s*(.*)$/i);
  if (m) {
    const msg = m[3].replace(/^error:\s*/i, '').trim();
    if (msg) return { file: m[1], line: Number(m[2]) || 1, title: 'Build', msg };
  }
  return null;
}

// 1) Scan log files for compile errors
try {
  if (fs.existsSync(LOGS_DIR)) {
    for (const f of fs.readdirSync(LOGS_DIR)) {
      const file = path.join(LOGS_DIR, f);
      if (!isSpringLog(file) || !fs.statSync(file).isFile()) continue;
      const content = fs.readFileSync(file, 'utf8');
      for (const rawLine of content.split(/\r?\n/)) {
        const a = parseCompileLine(rawLine);
        if (a && a.msg) add({ file: a.file, line: a.line, title: 'Build', msg: a.msg });
      }
    }
  }
} catch { /* never throw */ }

// 2) Scan surefire/failsafe XML
try {
  const root = process.cwd();
  for (const sub of ['target/surefire-reports', 'target/failsafe-reports',
                     'target/surefire-reports', 'target/failsafe-reports']) {
    const dir = path.join(root, sub);
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir)) {
      if (!/\.xml$/.test(f)) continue;
      const xml = fs.readFileSync(path.join(dir, f), 'utf8');
      // split into testcase blocks
      const blocks = xml.split(/<testcase\b/);
      for (let i = 1; i < blocks.length; i++) {
        const block = blocks[i];
        const tagMatch = block.match(/^([^>]*)>/);
        if (!tagMatch) continue;
        const tag = tagMatch[1];
        const classname = (tag.match(/\bclassname="([^"]+)"/) || [])[1] || '';
        const name = (tag.match(/\bname="([^"]+)"/) || [])[1] || '';
        if (!classname || !name) continue;
        const end = block.indexOf('</testcase>');
        const body = end === -1 ? block : block.slice(0, end);
        const failMatch = body.match(/<(failure|error)\b([^>]*)>/);
        if (!failMatch) continue;
        const failType = failMatch[1];
        const failAttr = failMatch[2];
        const message = (failAttr.match(/\bmessage="([^"]*)"/) || [])[1] || (body.match(/<(?:failure|error)[^>]*>([\s\S]*?)<\/(?:failure|error)>/) || [])[1] || '';
        // stack-frame line: at pkg.Class(Class.java:42)
        const frame = body.match(/\bat\s+[\w$.]+\(([A-Za-z0-9_.$]+)(?:\.java)?:(\d+)\)/);
        const filePath = classname.includes('.') ? `src/test/java/${classname.replace(/\./g, '/')}.java` : `src/test/java/${classname}.java`;
        add({
          file: filePath,
          line: frame ? Number(frame[2]) : 1,
          title: 'Unit test',
          msg: `${classname}#${name} — ${bound(message)}`,
        });
      }
    }
  }
} catch { /* never throw */ }

// ---------- emit ----------
let summaryOut;
try {
  summaryOut = fs.existsSync('ci-logs') ? 'ci-tool-logs' : 'ci-tool-logs';
} catch { summaryOut = 'ci-tool-logs'; }

// 1) ::error annotations
const printed = annotations.slice(0, MAX_ANNOTATIONS);
for (const a of printed) {
  console.log(`::error file=${escapeArg(a.file)},line=${a.line},title=${escapeArg(a.title)}::${escapeMsg(a.msg)}`);
}

// 2) $GITHUB_STEP_SUMMARY (best effort)
try {
  if (process.env.GITHUB_STEP_SUMMARY) {
    const lines = ['### CI failure annotations', ''];
    if (printed.length === 0) lines.push('- _No failures parsed (all logs clean or no failure files found)._');
    for (const a of printed) {
      lines.push(`- \`${a.file}\`:${a.line} — **${a.title}**: ${a.msg}`);
    }
    lines.push('');
    lines.push(`Artifact \`ci-tool-logs\` contains full logs (retention 7 days).`);
    fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, lines.join('\n') + '\n');
  }
} catch { /* never throw */ }

process.exit(0);
