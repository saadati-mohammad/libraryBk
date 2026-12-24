#!/usr/bin/env node
/**
 * scripts/verify-checklist-counts.mjs — fails CI when the CHECKLIST summary counts
 * drift from the actual table rows (frontend precedent: scripts/verify-checklist-counts.mjs).
 *
 * Reads docs/CHECKLIST.md:
 *   - counts rows starting with "| ☑ <n> |" (done) and "| ☐ <n> |" (open)
 *   - extracts the summary count from the "**جمع:** N کار" line (Persian or Latin digits)
 *   - compares: expected (summary) must equal actual (done + open)
 *
 * Exit 0 and prints a notice when they agree; exit 1 and prints a clear mismatch
 * message when they disagree (so CI fails loudly). Never throws — exits 0 on
 * unreadable/unparseable input with a clear warning (non-blocking).
 *
 * Usage: node scripts/verify-checklist-counts.mjs [checklistPath]  (default: docs/CHECKLIST.md)
 */
import fs from 'node:fs';

const file = process.argv[2] || 'docs/CHECKLIST.md';
const persianDigits = { '۰': '0', '۱': '1', '۲': '2', '۳': '3', '۴': '4', '۵': '5', '۶': '6', '۷': '7', '۸': '8', '۹': '9' };
const latinDigits = { '٠': '0', '١': '1', '٢': '2', '٣': '3', '٤': '4', '٥': '5', '٦': '6', '٧': '7', '٨': '8', '٩': '9' };

function toLatin(s) {
  return String(s).replace(/[۰-۹٠-٩]/g, (d) => persianDigits[d] || latinDigits[d] || d).replace(/[0-9]/g, (d) => d);
}

try {
  if (!fs.existsSync(file)) {
    console.warn(`::warning::checklist file not found: ${file} — verifier skipped`);
    process.exit(0);
  }
  const md = fs.readFileSync(file, 'utf8');

  const done = [...md.matchAll(/^\|\s*☑\s*\d+\s*\|/gm)].length;
  const open = [...md.matchAll(/^\|\s*☐\s*\d+\s*\|/gm)].length;
  const total = done + open;

  const summaryMatch = md.match(/جمع:?\*?\*?\s*([۰-۹٠-٩0-9]+)\s*کار/);
  let expected = null;
  if (summaryMatch) {
    const raw = toLatin(summaryMatch[1].trim());
    if (/^\d+$/.test(raw)) expected = Number(raw);
  }

  if (expected === null) {
    console.warn(`::warning::checklist summary line "**جمع:** N کار" not found in ${file} — verifier skipped (non-blocking)`);
    process.exit(0);
  }

  if (expected === total) {
    console.log(`::notice::checklist summary matches table rows: ${total} (done=${done}, open=${open})`);
    process.exit(0);
  }

  console.error(`::error::checklist summary drift: summary says ${expected} total, table has ${total} rows (done=${done}, open=${open}) — fix docs/CHECKLIST.md`);
  process.exit(1);
} catch (e) {
  console.warn(`::warning::checklist verifier failed: ${e.message || e} — skipped (non-blocking)`);
  process.exit(0);
}
