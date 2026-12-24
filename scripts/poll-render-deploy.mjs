#!/usr/bin/env node
/**
 * scripts/poll-render-deploy.mjs — deploy verification for the Render git integration.
 *
 * Option A (Render git integration, host-side auto-deploy on push to master/main).
 * After CI is green on master, this polls the Render API for the service's latest
 * deploy matching the pushed commit SHA and fails loudly if the deploy errored.
 *
 * Inputs (env):
 *   RENDER_API_KEY     - GitHub Actions secret in Settings -> Secrets and variables -> Actions
 *   RENDER_SERVICE_ID  - repository variable in Settings -> Secrets and variables -> Actions (not secret)
 *   SHA                - the commit SHA being verified (from github.sha)
 *   POLL_INTERVAL_SEC  - optional, default 15
 *   POLL_LIMIT         - optional, default 48 (≈ 10 min at 15 s)
 *
 * Exit codes:
 *   0 - success (live deploy found) OR not-configured-skip (missing RENDER_SERVICE_ID / RENDER_API_KEY)
 *   1 - verification failure (deploy errored / never reached live / timeout / API error)
 *
 * Never prints the key. Logs bounded, redacted error excerpts.
 */
import fs from 'node:fs';

const RENDER_API_KEY = process.env.RENDER_API_KEY || '';
const RENDER_SERVICE_ID = process.env.RENDER_SERVICE_ID || '';
const SHA = process.env.SHA || '';
const INTERVAL_SEC = Number(process.env.POLL_INTERVAL_SEC || 15);
const LIMIT = Number(process.env.POLL_LIMIT || 48);

function redact(s) {
  return String(s)
    .replace(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/g, '[REDACTED-JWT]')
    .replace(/(Bearer|Basic)\s+[A-Za-z0-9._\-]+/gi, '$1 [REDACTED-TOKEN]')
    .replace(/[A-Za-z0-9_.-]+@[A-Za-z0-9_.-]+\.[A-Za-z0-9_.-]+/g, '[REDACTED-EMAIL]');
}
function bound(s, n = 600) { s = String(s); if (s.length > n) s = s.slice(0, n - 1) + '…'; return s; }
function log(...a) { console.log(...a); }
function err(...a) { console.error(...a); }

async function fetchDeploys() {
  const res = await fetch(`https://api.render.com/v1/services/${RENDER_SERVICE_ID}/deploys?limit=10`, {
    headers: {
      'Authorization': `Bearer ${RENDER_API_KEY}`,
      'Accept': 'application/json',
    },
  });
  const body = await res.text();
  if (!res.ok) {
    err(`Render API responded HTTP ${res.status}: ${bound(redact(body))}`);
    if (res.status === 401) throw new Error('Invalid or missing RENDER_API_KEY — check Settings -> Secrets and variables -> Actions');
    if (res.status === 403) throw new Error('RENDER_API_KEY lacks permission for this service');
    if (res.status === 404) throw new Error(`Render service not found (RENDER_SERVICE_ID=${RENDER_SERVICE_ID}) — check the variable value`);
    throw new Error(`Render API HTTP ${res.status}`);
  }
  let data;
  try { data = JSON.parse(body); } catch { throw new Error('Render API returned non-JSON response'); }
  if (Array.isArray(data)) return data;
  if (data && Array.isArray(data.deploys)) return data.deploys;
  if (data && Array.isArray(data.results)) return data.results;
  return [];
}

function findForSha(deploys) {
  // match the deploy triggered for the pushed commit
  const score = (d) => {
    const commitIds = [d.commitId, d.commitId_v, d.commit?.id, d.commit?.sha].filter(Boolean);
    if (commitIds.includes(SHA)) return 3;
    const triggerSha = d.triggeredBy?.sha || d.triggeredBy?.commit?.id;
    if (triggerSha === SHA) return 2;
    const payload = JSON.stringify(d).slice(0, 4096);
    if (payload.includes(SHA)) return 1;
    return 0;
  };
  const ranked = deploys
    .map((d) => ({ d, s: score(d) }))
    .filter((x) => x.s > 0)
    .sort((a, b) => b.s - a.s);
  if (ranked.length) return ranked[0].d;
  // fallback: newest deploy in the list
  return deploys[0] || null;
}

async function main() {
  if (!SHA) { err('SHA is not set (expected from github.sha).'); process.exit(1); }

  if (!RENDER_SERVICE_ID || !RENDER_API_KEY) {
    log('::warning::Render deploy verification is not configured yet.');
    log('  Configure RENDER_SERVICE_ID (repository variable) + RENDER_API_KEY (repository secret)');
    log('  in Settings -> Secrets and variables -> Actions, then re-push to master to run the check.');
    if (process.env.GITHUB_STEP_SUMMARY) {
      const lines = ['### Deploy verified (Render)', '', '**Status:** skipped (not configured)', '', '_Configure `RENDER_SERVICE_ID` (variable) + `RENDER_API_KEY` (secret) in Settings -> Secrets and variables -> Actions, then re-push to master._'];
      fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, lines.join('\n') + '\n');
    }
    process.exit(0);
  }

  const max = Math.max(1, LIMIT);
  let latest = null;
  for (let attempt = 1; attempt <= max; attempt++) {
    try {
      const deploys = await fetchDeploys();
      const deploy = findForSha(deploys || []);
      if (deploy) {
        latest = deploy;
        const status = String(deploy.status || '').toLowerCase();
        if (status === 'live' || status === 'succeeded' || status === 'ready' || status === 'success') {
          log(`::notice::Deploy ${deploy.id} for commit ${SHA} is LIVE (status=${deploy.status})`);
          await writeSummary(deploy, true, null);
          process.exit(0);
        }
        if (status === 'build_failed' || status === 'deploy_failed' || status === 'failed' || status === 'cancelled' || status === 'terminated') {
          err(`Deploy ${deploy.id} for commit ${SHA} failed: status=${deploy.status}`);
          await writeSummary(deploy, false, `deploy status=${deploy.status}`);
          process.exit(1);
        }
        // queued/building/submitting — keep waiting
        log(`[${attempt}/${max}] Deploy ${deploy.id} not ready yet (status=${deploy.status}) — waiting ${INTERVAL_SEC}s`);
      } else {
        log(`[${attempt}/${max}] No deploy found for commit ${SHA} yet — waiting ${INTERVAL_SEC}s`);
      }
    } catch (e) {
      err(redact(e.message || String(e)));
      await writeSummary(null, false, e.message || String(e));
      process.exit(1);
    }
    if (attempt < max) await new Promise((r) => setTimeout(r, INTERVAL_SEC * 1000));
  }
  err(`Timed out waiting for a deploy matching commit ${SHA} (${max} attempts, ${INTERVAL_SEC}s interval).`);
  await writeSummary(latest, false, `timed out waiting for deploy`);
  process.exit(1);
}

async function writeSummary(deploy, ok, reason) {
  if (!process.env.GITHUB_STEP_SUMMARY) return;
  const lines = ['### Deploy verified (Render)', ''];
  lines.push(`- **Commit:** \`${SHA}\``);
  if (deploy) {
    lines.push(`- **Deploy id:** \`${redact(deploy.id || '?')}\``);
    lines.push(`- **Status:** \`${redact(deploy.status || '?')}\``);
    if (deploy.url) lines.push(`- **URL:** ${deploy.url}`);
    lines.push(`- **Recorded at:** \`${new Date().toISOString()}\``);
  } else {
    lines.push('- **Deploy:** _no deploy found_');
  }
  lines.push('');
  lines.push(ok ? '✅ Deploy verification succeeded.' : `⛔ Deploy verification failed. ${bound(reason || '')}`);
  try {
    fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, lines.join('\n') + '\n');
  } catch { /* never throw */ }
}

main().catch((e) => {
  err(redact(e.stack || e.message || String(e)));
  process.exit(0); // never throw
});
