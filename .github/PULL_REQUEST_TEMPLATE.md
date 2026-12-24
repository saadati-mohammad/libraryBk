## PR checklist — light gates only

**Local** (seconds, no DB/containers needed):
- [ ] `./mvnw -q compile`
- [ ] `./mvnw checkstyle:check` (if configured)

**Never locally:** full test suites, `verify`, packaging, deploys — all heavy work lives in GitHub Actions (`ci.yml`).

**Before merge:**
- [ ] CI is green on this PR — cite the run URL (`Actions` tab → run → green). No status claims without a run ID.
- [ ] Contract / API changes update the frontend pin + docs together (never drift).
- [ ] No secrets, tokens, or PII in logs, comments, or summary.

**Notes:**
- Deploy happens host-side on merge (Render). Deploy verification runs in `deploy.yml`.
- Docs-only PRs skip the heavy jobs; `CI gate` still reports a check.
