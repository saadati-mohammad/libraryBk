# Library Management System — Production-Grade Product Transformation Spec

> **Audience:** an autonomous coding agent with full access to the frontend (Angular) and backend (Spring Boot) repositories.
> **Goal:** turn a university-project library system into a commercial, production-grade, market-leading product that can be sold as **SaaS subscriptions**, **on-premise licensed installs**, and to **both public libraries and university libraries**.
> **Language of the product UI:** Persian (fa-IR, RTL, Jalali calendar by default). The system must be i18n-ready so other languages can be added.

---

## 0. How to work (read first)

1. **Audit before you change.** Read both repos fully. Produce `docs/AUDIT.md` listing: architecture, entities, endpoints, security setup, license gate (`KG.bat` is an offline license-key generator — understand and keep/upgrade it), every screen, every defect you find. Only then start implementing.
2. **Work in phases** (Section 14). Finish and verify each phase before the next. Commit per logical unit with clear messages. Never leave the app in a non-building state.
3. **Do not break existing behavior silently.** Every schema change goes through a **Flyway migration** (never `ddl-auto=update`). Provide data migration for existing rows.
4. **You may install any dependency or tool you need** (npm / Maven / Docker / Playwright browsers / linters / generators). Prefer well-maintained, permissively licensed libraries (MIT/Apache-2.0/BSD). Record every new dependency and its license in `docs/THIRD_PARTY.md`. Avoid GPL/AGPL in the shipped product.
5. **Definition of Done for every task:** implemented (FE + BE), validated, authorized, audited, i18n'd (fa + en), accessible (WCAG 2.2 AA), responsive, dark-mode correct, covered by unit + integration + e2e tests where meaningful, documented (OpenAPI + user docs), no console errors, lint + typecheck clean.
6. **If a requirement is ambiguous**, pick the industry-standard behavior (Koha / Evergreen / Alma / Sierra conventions), document the decision in `docs/DECISIONS.md`, and continue. Do not stop to ask unless it is truly blocking.
7. **Final deliverable:** the running system seeded with realistic demo data, all tests green, a production Docker build, installer docs, and `docs/CHANGELOG.md` summarizing everything.

### Current stack (from the provided files — verify in repo)
- **Frontend:** Angular 22.2 (standalone, `@angular/build`), Angular Material (azure-blue prebuilt theme), Tailwind 4, Vazirmatn font, FullCalendar 7, Chart.js + ng2-charts, `@zxing/browser` + `@zxing/library` (barcode scanning), `jalaali-js`, `temporal-polyfill`, `qrcode`, service worker (PWA), Vitest, Playwright + axe-core.
- **Backend:** Spring Boot 4.1.1, Java 21, Spring MVC, Spring Security (JWT via jjwt), WebSocket/STOMP, JPA + Hibernate Envers (audit), Flyway, MySQL (prod) / H2 (dev/test), Spring Mail, Apache POI + fastexcel (Excel), springdoc OpenAPI.

---

## 1. Findings from the current UI (screenshot review) — everything below MUST be fixed

### 1.1 Public / unauthenticated pages
| # | Finding | Required fix |
|---|---------|--------------|
| P1 | Home: "Recently added" shows "در حال دریافت فهرست کتاب‌ها…" and never resolves; Catalog shows "0 عنوان" + endless loading; Categories shows endless "در حال دریافت موضوع‌ها…". No error/empty/retry states. | Implement proper **skeleton → data / empty / error+retry** states on every async view. Never show infinite loading. |
| P2 | Home copy/design is generic; hero is nice but content below is empty ("subjects appear after books are registered"); weak trust/value signals; a odd line "فهرست زندهٔ کتابخانه، بدون عنوان ساختگی". | Redesign landing as a real **OPAC home** (Section 5). Remove awkward copy. Use tenant branding (name, logo, colors). |
| P3 | Browser tab shows the **default Angular favicon**; tab titles inconsistent ("کتابخانه | کشف کتاب‌های تازه", "موضوع‌های کتاب | کتابخانه", "کتابخانه آنلاین | جست‌وجو، رزرو و بیگیری"). | Per-tenant favicon/app icons, consistent title pattern `Page — Library Name`, correct `<meta>`/Open Graph, `lang="fa" dir="rtl"`. |
| P4 | Catalog has only text search, one subject dropdown, one sort. No book detail page, no availability, no covers shown. | Full OPAC search with facets + book detail page (Section 5). |
| P5 | Nav has both "ورود اعضا" (primary button) and "عضویت" — confusing; login page has a different, stripped-down header. | Unified header: Login / Sign up clearly differentiated; logged-in state shows avatar menu. |
| P6 | Footer is minimal. | Real footer: hours, address, contact, social, policies, language switch, accessibility statement, "Powered by" (removable via license). |

### 1.2 Registration (`/register`)
| # | Finding | Required fix |
|---|---------|--------------|
| R1 | **"Create account" button is disabled with no explanation** even when the form looks filled (screenshot: 8-char password with 12 min, repeat password empty). User cannot tell what is wrong. | **Never silently disable submit.** Keep button enabled; on submit (or on blur) show **inline, field-level, specific messages** adjacent to each invalid field, scroll/focus the first invalid field, and show an error summary (`role="alert"`). Show live **password requirement checklist** (length ≥ 12 ✓/✗, match ✓/✗, strength meter). |
| R2 | No **show/hide password** toggle on password and repeat-password (login has one, register does not). Fields must also not be forced into dot-only mode with no way to verify. | Add visible toggle (eye icon, accessible label, `aria-pressed`) on all password fields app-wide via one shared component. |
| R3 | National ID (کد ملی) is mandatory with the helper "to link the account to the membership record". **This is an account-takeover risk** (anyone who knows a person's national ID + email could claim their member record). | Linking to an existing member record must require **proof**: library-issued membership number + OTP (SMS/email), or staff approval. Add **email verification** and optional **phone OTP**. National ID must be **optional/configurable per tenant** (Iranian checksum validation when enabled; passport/other ID for foreigners; student ID for universities). |
| R4 | No CAPTCHA/rate limiting, no terms/privacy consent, no marketing consent. | Add rate limiting + bot protection (pluggable: hCaptcha/Turnstile/self-hosted), required Terms/Privacy checkbox (configurable text), consent logging. |
| R5 | Phone field accepts `+98…`; no normalization/validation messaging. | Normalize to E.164, validate Iranian mobile format when region = IR, clear errors. |
| R6 | Registration flow is identical for all library types. | Registration modes per tenant: **open**, **approval-required**, **invite-only**, **SSO-only (university)**. |

### 1.3 Login
| # | Finding | Required fix |
|---|---------|--------------|
| L1 | Login button is **blue** — off-brand vs. green theme; look differs from rest of app. Browser-autofill light-blue field background clashes. | Apply design system tokens (Section 4). |
| L2 | "Forgot password" exists — verify it actually works end-to-end (email token, expiry, single-use, rate-limited). | Implement/verify full reset flow + SMS option. |
| L3 | Default `admin` account. | **No default credentials in production.** First-run setup wizard forces creation of the owner account with a strong password. Seed demo users only in demo profile. |
| L4 | No MFA, no lockout feedback, no session management. | TOTP 2FA (+ backup codes) for staff (mandatory option), progressive lockout with clear message, "active sessions/devices" page with revoke, refresh-token rotation, idle timeout. |

### 1.4 Admin shell (all staff pages)
| # | Finding | Required fix |
|---|---------|--------------|
| A1 | Top nav has 7 flat items, no global search, no notifications, no quick-actions, no breadcrumbs. Does not scale. | Redesign shell: collapsible **side navigation** (grouped: Circulation, Catalog, Members, Reports, Administration) + top bar with **global search (Ctrl/Cmd+K command palette)**, quick actions ("New loan", "Return"), notification bell, language, theme, user menu. Mobile-friendly. |
| A2 | **Inconsistent visual language** between pages: Books/Members use big white cards with yellow + green + purple + blue + red buttons; Staff accounts and Input devices use another style (eyebrow label + narrower cards); Loans uses green box etc. Multiple button palettes. | One **design system** (Section 4): one primary, one secondary, one destructive, consistent card/table/form/modal patterns. |
| A3 | **Dark mode contrast bugs:** page titles on *Devices* and *Staff accounts* are dark green on dark navy (nearly invisible); user-menu "خروج" is low contrast; some helper texts too dim; empty-state icons washed out. | Fix with semantic color tokens; run axe-core contrast checks on every page in both themes in CI. |
| A4 | Dashboard: stat cards show tiny dot-sized "0"; **chart month labels are Gregorian transliterations (ژوئن/ژوئیه/اوت…)** while the rest of the app is Jalali; stray "(" character at the bottom of "Recent loans" card; empty chart with bare axis "1/0". | Real KPI cards (big numbers, trend deltas, click-through), Jalali/Gregorian per tenant setting consistently, meaningful empty states, remove stray glyph, richer widgets (Section 6.9). |
| A5 | Tables have no pagination controls, sorting, column chooser, bulk actions, export, row detail drawer, density options visible in the empty state. | Standard **data-grid** component (Section 4.4). |
| A6 | Filters are hidden behind a "show filters" button and are plain text boxes for fields that should be selects (status/membership type/language). | Always-visible search bar + advanced filter drawer with proper controls, saved filters, removable filter chips. |
| A7 | Empty states are plain text. | Illustrated, actionable empty states ("Add your first book", "Import from Excel", "Load demo data"). |
| A8 | No visible tenant/library name, no help, no keyboard shortcuts, no onboarding. | Branding in shell, contextual help links, shortcut cheatsheet (`?`), guided first-run checklist. |

### 1.5 Books (`/book`)
| # | Finding | Required fix |
|---|---------|--------------|
| B1 | **Domain model flaw: no distinction between a bibliographic record and physical copies.** The form has a single "تعداد نسخه" (number of copies) integer. Loans are made by *book + ISBN*, so two copies of the same title cannot be tracked individually (who has which copy, which is lost/damaged). | Introduce **Work/Title → Edition(Instance) → Item(Copy)** model (Section 6.1). Each item has its own **barcode / accession number**, status, location, condition. **Loans and returns scan the item barcode, not the ISBN.** |
| B2 | Table columns omit availability, copy counts, ISBN-13, location, publisher, year. | Columns: cover, title (+subtitle), authors, subject(s), publisher/year, ISBN, call number, copies available/total, status, actions. User-configurable. |
| B3 | Form fields use **free text where structured data is required**: Subject (single text), Author (single text), Publisher (text), Language (text, e.g. "فارسی"), Edition (text), Membership type (text). | Authors/contributors as **many-to-many entities with roles** (author, translator, editor, illustrator) with autocomplete + authority control (dedupe/merge); Subjects as hierarchical **taxonomy** (multi-select, DDC/LCSH/Persian subject headings supported); Publisher as entity; Language as ISO 639 select (fa, en, ar, …); Series + volume; Edition statement. |
| B4 | Placeholder typo: "ISBN-10 یا **SBN**-13". Many placeholders are fake examples that look like values. | Fix; use proper labels + helper text; placeholders only as hints. |
| B5 | ISBN fields accept anything. | Validate ISBN-10/13 checksum, auto-convert 10↔13, detect duplicates (warn + offer "add copy to existing title"). |
| B6 | Add-book modal is a long scroll inside a small dialog with the scan/lookup panel on top. Redundant double upload control for cover (drop zone **and** a button). Two checkboxes ("continuous registration", "review queue") are cryptic. | Replace with a **full-page / wide drawer wizard**: (1) Find by ISBN/scan/title lookup → (2) Review & edit metadata → (3) Add copies (barcodes) & location → (4) Cover → Save. One upload control with preview, crop, drag-drop, paste, URL fetch (permitted sources only). "Continuous registration" renamed **"Rapid cataloging mode"** with explained behavior. |
| B7 | Lookup says results come from several public catalogs and "may not cover all books". | Implement pluggable **metadata providers** with caching, rate limits, and respect for each provider's ToS: Open Library, Google Books, Library of Congress / other **Z39.50 / SRU** targets (incl. National Library of Iran if available), user-configurable. Show provenance per field; let staff pick between candidates. |
| B8 | **ISBN barcode camera scanner**: the live preview is shown as a solid **orange block**; no scan guide. | See Section 7 (Scanner UX): viewfinder with **thin red scan-line animation**, corner brackets, dim outside region, torch/camera switch, beep + vibration + success flash, continuous mode, manual fallback. The red line must sit over exactly the region that is decoded (crop the decode area to the guide box). |
| B9 | Missing metadata: price, acquisition date/source/vendor, donation flag, condition, audience level, page/dimension, table of contents, tags, series, cover back, call number split (Dewey + Cutter + year), item type (book, periodical, thesis, DVD, e-book, map…). | Add as appropriate (Section 6.1). |
| B10 | Excel import: only a template + 10 MB limit + "preview" button; no mapping, no row-level error report. | Robust importer: column mapping UI, dry-run preview, per-row validation errors downloadable as Excel, duplicate strategy (skip/merge/update), async job with progress, undo/rollback of an import batch, CSV + MARC support. Also **export** (Excel/CSV/MARC21/UNIMARC/JSON). |
| B11 | No label/spine/barcode printing; no QR; no bulk actions (change location/status/delete/print labels). | Label designer + print (Code128/EAN-13/QR, Avery-like sheets, thermal 40×30/58mm), bulk operations. |
| B12 | Delete/edit has no history. | Per-record **history tab** (Envers) with diff and "restore". Soft delete with trash. |

### 1.6 Members (`/person`)
| # | Finding | Required fix |
|---|---------|--------------|
| M1 | "Membership type" is a **free-text** field ("standard, special"). | **Membership plans** entity (Section 6.2): loan period, max loans, max reservations, renewals, fines policy, fee, validity, allowed item types. Select, not text. |
| M2 | National ID is mandatory; no member number, no expiry, no card. | Auto/manual **member number + barcode/QR card**, join date, **expiry & renewal**, printable/PDF/Apple-Google Wallet-style digital card (QR) in member portal. |
| M3 | No member categories (public / student / faculty / staff / child). University context absent. | Member categories + **university fields** (student/staff ID, faculty, department, degree, entry year, status) configurable on/off per tenant. |
| M4 | No guardian for minors, no blocks/notes, no fine balance, no borrowing history on the member page. | Member **profile page** with tabs: Overview, Loans (current/history), Reservations, Fines & payments, Notes, Documents, Audit. Block/ban with reason, guardian link, privacy-safe history policy (anonymize after N days if configured). |
| M5 | Photo upload is clunky (dropzone + button duplicate); no webcam capture. | Single photo control + **webcam capture** + crop. |
| M6 | Filters use text boxes for status/membership. | Selects + chips. |
| M7 | Birth date field is Jalali with a calendar button — good — but error hint "can't be after today" is always visible; the field placeholder looks like real data (۱۴۰۵/۰۷/۱۹). | Jalali/Gregorian-aware date picker component used app-wide; show errors only when relevant. |
| M8 | Excel import for members same limitations as B10. | Same importer framework; also **bulk-sync from university SIS** (CSV/LDAP/API). |

### 1.7 Loans (`/loan`)
| # | Finding | Required fix |
|---|---------|--------------|
| LN1 | Loan form picks *book* (title) + member; scan target dropdown says "book barcode (شابک)". Because of B1, wrong entity. Due date not visible/choosable. | Circulation desk redesign (Section 6.3): **two big scan inputs** — *Member card* then *Item barcodes* (multiple, rapid). Due date computed by policy and shown; override with permission + reason. |
| LN2 | Return is "scan ISBN, system finds the active loan, asks you to confirm" — ambiguous with several copies. | Return by **item barcode**, instant, with audible/visual result; auto-detect holds → "Route to hold shelf for <member>", overdue → fine dialog, damaged/lost flows. |
| LN3 | No renewals, no fines, no receipts, no overdue notices, no block rules (member expired, over limit, has fines). | Implement all (Section 6.3–6.5). Policy engine with clear human-readable denial reasons and staff override. |
| LN4 | Status dropdown includes labels such as "بازگشتی" (ambiguous). | Clear statuses: Active, Overdue, Due soon, Returned, Lost, Claimed returned. |
| LN5 | Filters limited to national ID, ISBN-13, status. | Filter by member, item barcode, title, date ranges, branch, staff. |
| LN6 | Page layout: a green "scan to return" box floats inside the filters area, confusing. | Dedicated **Quick Return** and **Quick Checkout** modes (full-screen desk mode). |

### 1.8 Reservations (`/reservation`)
| # | Finding | Required fix |
|---|---------|--------------|
| RS1 | New-reservation form shows **red errors immediately on open** (pristine form) and the messages sit *above* the wrong fields ("select a member from the list is required" appears between fields, a stray "ثبت" tooltip floats). | Validation only after interaction/submit; message directly under its field; fix tooltip glitch. |
| RS2 | Reservation = member + book + manual expiry date (default +14 days). A reservation should be a **queue (hold) on a title**, fulfilled by the next returned copy. | Real **hold queue** with position, auto-assign on return, hold-shelf pickup window (e.g., 3 days), auto-expire, notifications (email/SMS/push), staff & member cancellation, priority rules, "hold on available item → pull from shelf" list. |
| RS3 | Calendar view uses Jalali month, but legend only shows "reservation date / expiry date". | Keep Jalali calendar; add event details popover, drag-less read-only, filters; list ↔ calendar toggle persisted. |
| RS4 | Autocomplete shows "no member found" with no way to create. | "Create new member" inline action. |

### 1.9 Staff accounts (`/staff-accounts`)
| # | Finding | Required fix |
|---|---------|--------------|
| S1 | Only two roles (Librarian, System admin). | **Granular RBAC**: permissions matrix, custom roles, branch scoping (Section 6.8). |
| S2 | Creating account requires manual password; "recovery email not registered" shown in the list. | Invite-by-email flow (set-password link), force 2FA setup, show last login, sessions, status, role chips. |
| S3 | Page style inconsistent with others (see A2). | Apply shell + design system. |

### 1.10 Input devices (`/input-devices`)
| # | Finding | Required fix |
|---|---------|--------------|
| D1 | Very technical, developer-facing UI: raw strings like `system-default`, `keyboard-wedge, usb, bluetooth, wifi, configurable-terminator` and "domain · 0" leak into the UI; labels mix English/Persian. | Rewrite as a **"Scanners & devices" settings page** in plain language with a **setup wizard** ("Plug in your scanner → scan the test code → we detect prefix/suffix automatically"). |
| D2 | "Scan test box" says slow manual typing is not recognized as a scanner — good idea; hidden at the bottom. | Keep and surface as step 2 of the wizard with real-time feedback (speed, length, terminator, symbology guess). |
| D3 | Per-form policy table is confusing (form, station, staff, allowed methods, default). | Simplify: global default + per-station override. |
| D4 | Device token shown only as hashed; revoke is mentioned in text. | Device list with last seen, owner, station, revoke button, rename. |

### 1.11 Cross-cutting
- Mixed UI libraries/styles (Material + custom + Tailwind) → unify.
- Browser-native `<select>` with chevrons on the left clash in RTL; custom tooltips differ in style (some white-on-black native, some custom).
- Digits: decide per setting (Persian vs Latin digits), apply consistently in tables, dates, forms, charts.
- No i18n infrastructure for additional languages, no feature flags, no tenant settings UI, no notifications center.

---

## 2. Product vision & positioning

**"The most complete, most pleasant library system in the Persian-speaking market — and globally competitive."**

- **Two editions in one codebase**, switchable by *tenant profile*:
  - **Public Library profile:** simple borrowers (no university fields), open registration, optional fees.
  - **University Library profile:** member categories (student / faculty / staff / alumni / external guest), **external members allowed only if the university enables it**, SSO/LDAP/SIS integration, course reserves, ILL, thesis repository.
- **Three delivery models:** (1) **SaaS multi-tenant** (subscription), (2) **On-premise** single-tenant (Docker/installer + license file), (3) **Managed hosting**.
- **Buyers' objections to kill:** "no standards (MARC/Z39.50/SIP2)", "no RFID/self-checkout", "bad UX", "no reports", "can't migrate our data", "no Persian/Jalali support", "no support/SLA", "not secure", "can't integrate with our university systems".

---

## 3. Architecture & platform requirements

### 3.1 Multi-tenancy & licensing
- Tenant model: `tenant_id` on all business tables (or schema-per-tenant — choose, document in DECISIONS.md), enforced in a single repository/filter layer (no accidental cross-tenant leaks; add automated tests proving isolation).
- **On-prem licensing:** upgrade the existing offline license gate: signed license file (Ed25519/RSA), contains customer, edition (Public/University/Enterprise), limits (branches, members, staff seats, items), modules, expiry, grace period, hardware/instance binding (optional). Admin "License" page showing status & limits, graceful read-only mode after expiry (never data loss), offline renewal flow. Keep the key-generator tool out of shipped artifacts; provide a separate internal CLI/web tool for the vendor.
- **SaaS:** plans, usage metering (members/items/storage), billing hooks (Stripe + Iranian gateways like Zarinpal/IDPay abstracted behind an interface), trial mode, custom domain + tenant branding.
- **Feature flags/modules** per edition (e.g., RFID, SIP2, ILL, digital lending).

### 3.2 Backend (Spring Boot)
- Layered, modular (consider Spring Modulith): `catalog`, `circulation`, `members`, `holds`, `fines`, `acquisitions`, `serials`, `notifications`, `reports`, `integration`, `admin`, `licensing`, `audit`.
- DTO-based API (no entity leakage), MapStruct, global exception handler returning **RFC 9457 Problem Details** with stable machine-readable `code` + localized `message` + field errors.
- **Pagination/sorting/filtering/specification** standard on all lists; consistent `Page<T>` envelope; ETag/If-Match optimistic locking on edits.
- **Validation:** Bean Validation + custom validators (ISBN, Iranian national ID checksum, phone, dates). Same rules mirrored in FE.
- **Transactions & concurrency:** circulation operations (checkout, return, renew, hold-fulfill) are atomic and race-safe (pessimistic/optimistic locks; unique constraint "one active loan per item"). Add concurrency tests.
- **Async jobs:** import/export, notifications, reports, overdue sweeps via a job framework (Spring Scheduler + persisted job table; ShedLock for cluster safety). Progress via WebSocket/SSE.
- **File storage abstraction:** local FS / S3-compatible (MinIO) for covers, photos, attachments; image resizing (thumbnails, WebP), virus-scan hook, size/type allow-list.
- **Caching:** Caffeine/Redis for hot reads (catalog search facets, settings).
- **Search:** start with MySQL FULLTEXT + good indexes; design a `SearchService` interface so **OpenSearch/Elasticsearch/Meilisearch** can be swapped in. Persian-aware analysis: normalize ي/ی, ك/ک, ZWNJ (نیم‌فاصله), Arabic/Persian digits, diacritics, stemming; typo tolerance; transliteration search (Finglish optional). Autocomplete/suggest endpoint.
- **Observability:** structured JSON logs w/ correlation IDs, Micrometer metrics, Prometheus endpoint, health/readiness probes, OpenTelemetry tracing.
- **Config:** 12-factor, profiles (`dev`, `test`, `prod`, `demo`), secrets from env/Vault, **no secrets in repo**; validate config at startup with clear errors.
- **DB:** MySQL 8 prod; indexes reviewed (EXPLAIN on search/list queries); Flyway repeatable seeds for reference data; Envers audit tables; soft-delete where needed; UTC timestamps + tenant timezone (default Asia/Tehran).
- **API:** OpenAPI 3 accurate & complete, versioned `/api/v1`, generated TS client for Angular (e.g., openapi-generator) to remove hand-written drift.
- **Integrations (see Section 8).**

### 3.3 Frontend (Angular)
- Standalone components, **signals**, zoneless-ready where feasible, OnPush everywhere, typed reactive forms, lazy-loaded routes, route guards by permission, resolvers, error boundary + global HTTP interceptor (auth refresh, problem-details mapping, retry/backoff).
- **State:** signal-based stores per feature; optimistic updates where safe.
- **Forms:** one reusable form-field system (label, hint, error, required marker, a11y wiring), shared validators, `ControlValueAccessor` components: Jalali date picker, phone input, ISBN input, autocomplete/entity picker, tag/multi-select, money input, password with toggle.
- **i18n:** Angular i18n or Transloco; fa (default) + en; RTL/LTR switch; Jalali/Gregorian + Latin/Persian digits as tenant/user settings; ICU plurals; number/date/currency formatting through a single service.
- **PWA:** installable, offline-capable *circulation desk* queue (offline checkout/return queued & synced with conflict handling) — a headline feature for libraries with flaky internet.
- **Performance:** budgets enforced in CI, virtual scroll for big lists, image lazy-loading, bundle analysis, Lighthouse ≥ 90 on public pages.
- **Quality:** ESLint clean, strict TS, Vitest unit tests, Playwright e2e (all critical flows), axe a11y checks in CI, visual regression snapshots for key screens in light + dark.

---

## 4. Design system & UX (the "wow" requirement)

### 4.1 Principles
Clear, calm, fast, keyboard-first for staff, delightful for patrons. A new librarian must complete a checkout within **60 seconds of first login** without training.

### 4.2 Tokens
- Single semantic token set (CSS variables): `--color-bg`, `--color-surface`, `--color-text`, `--color-text-muted`, `--color-primary`, `--color-primary-contrast`, `--color-danger`, `--color-warning`, `--color-success`, `--color-info`, borders, radii, shadows, spacing scale, type scale, motion durations. Light and dark values for each. **Tenant branding** overrides primary/accent + logo at runtime (with automatic contrast validation so a bad brand color can't break accessibility).
- Typography: Vazirmatn (variable) for fa; Inter (or system) for Latin; proper Persian line-height; tabular numerals in tables.
- Icons: one set (Material Symbols or Lucide), RTL-mirrored where directional.

### 4.3 Components (build once, reuse)
Buttons (primary/secondary/tertiary/destructive/icon, loading state), inputs, selects (custom, searchable, RTL-correct), combobox/entity picker, date picker (Jalali+Gregorian), toggle, checkbox/radio groups, tabs, stepper, dialog/drawer, toast/snackbar (with undo), banner, tooltip (single style), badge/status chip, avatar, card, stat card w/ sparkline, empty state, skeleton, pagination, breadcrumbs, command palette, file uploader, image cropper, stepper wizard, timeline, charts wrappers.

### 4.4 Data grid
Server-side pagination/sort/filter, column resize/reorder/visibility (persisted), sticky header, row selection + bulk actions bar, row-expand/detail drawer, inline status chips, export (CSV/Excel/PDF of current view), saved views, keyboard navigation, density toggle, RTL correct, responsive (cards on mobile).

### 4.5 UX rules
- **Never disable a primary action without telling the user why** (tooltip/helper text) — prefer enabled + inline validation.
- Inline validation on blur; error summary on submit; focus first error.
- Every async action: loading → success toast (with undo when possible) → error with retry and a support code.
- Destructive actions: confirm with consequence text; offer undo/soft-delete.
- Confirmation dialogs name the object ("Delete member «Ali Mohammadi»?").
- Preserve user input on errors; autosave drafts for long forms.
- Keyboard shortcuts for desk work (F2 new loan, F3 return, `/` focus search, Esc close).
- Sound + color + icon feedback on scans (accessible: never color alone).
- Microcopy: friendly, consistent Persian; no developer jargon.
- Motion: subtle, respects `prefers-reduced-motion`.
- Responsive: desktop-first for staff, **mobile-first for patron portal**; tablet kiosk layouts.
- WCAG 2.2 AA minimum: contrast, focus visible, labels, ARIA live regions for scan results, skip links, screen-reader tested.

---

## 5. Patron-facing: OPAC + Member Portal

### 5.1 Public OPAC (no login)
- Hero search with scope selector (All / Title / Author / Subject / ISBN / Series), **instant suggestions** (titles, authors, subjects), recent searches.
- Home sections: new arrivals, most borrowed, trending, staff picks, subject tiles with covers, upcoming events/news, opening hours widget, "Ask a librarian".
- **Search results:** cover, title, authors, year, publisher, format badge, **availability badge** ("2 of 3 available — Main branch, Shelf A2"), facets (subject, author, language, year range, format, branch, availability, audience), sort (relevance, newest, title, popularity), grid/list toggle, shareable URLs, pagination/infinite scroll.
- **Book detail page:** large cover, full metadata, summary/TOC, item table (barcode, branch, location, status, due date), "Reserve/Place hold" CTA, similar books, same author/series, subject links, share, QR, citation export (BibTeX/RIS/APA), JSON-LD `schema.org/Book` for SEO.
- Static pages: About, Hours, Contact, Policies, FAQ (admin-editable CMS blocks).
- SEO: SSR/prerender for public pages (Angular SSR), sitemap, canonical URLs.

### 5.2 Member portal (logged in)
- Dashboard: current loans with **due-date countdown**, one-click **renew**, holds with queue position, fines due + pay online, notifications.
- History, reading lists/wishlist/favorites, personal shelves, ratings & reviews (moderated), reading stats/streaks (gamification, optional), book suggestions (purchase requests), notification preferences (email/SMS/push/Telegram), profile & privacy (download/delete my data), digital membership card (QR + brightness boost), family/child accounts.
- Self-service: join online (per registration mode), renew membership, pay fees, report lost card.
- Personalized recommendations (start with collaborative + content-based on subjects/authors; keep simple and explainable).

---

## 6. Staff-facing core domain (specification)

### 6.1 Catalog
- Entities: `Work`, `Edition` (bibliographic record: ISBN, publisher, year, edition statement, language, pages, format/media type, series, price), `Item` (barcode/accession, branch, location (section/shelf/row/column), call number, status, condition, acquisition info, notes, loan-type, RFID tag UID), `Contributor` (+role), `Subject` (hierarchical), `Publisher`, `Series`, `Branch`, `Location`.
- Item statuses: Available, On loan, On hold shelf, In transit, In repair/binding, Missing, Lost, Withdrawn, Reference-only (no loan), Not-for-loan.
- Item types: book, periodical/issue, thesis/dissertation, DVD/CD, e-book (link/file), map, game, equipment (laptops, chargers) — each with its own loan rules.
- **Import/export:** MARC21 & UNIMARC (read/write, via a library like marc4j), MARCXML, CSV/Excel, ONIX optional; **Z39.50/SRU copy-cataloging** client.
- **Authority control:** merge/dedupe authors, publishers, subjects (with redirect "see also").
- **Duplicate detection** by ISBN / normalized title+author+year.
- **Cover management:** upload, fetch from providers, generated placeholder cover (initials + color) when none.
- **Withdrawals/weeding:** reports of low-circulation items, withdraw with reason.
- **Inventory/stocktaking (انبارگردانی):** the "inventory" input form exists in device settings — implement/finish a real feature: start session per location, scan shelf items (supports rapid + offline), live reconciliation (found / missing / misplaced / unexpected), mark missing, report, close session.
- **Labels:** barcode, spine labels, shelf labels, member cards — template designer + print.

### 6.2 Members
- Entities: `Member`, `MembershipPlan`, `MemberCategory`, `Guardian`, `MemberNote`, `MemberBlock`.
- Plans define: loan period per item type, max concurrent loans, max holds, renewal limit, grace days, fine rate/cap, membership fee & validity, allowed branches, allowed item types.
- Statuses: Pending, Active, Suspended, Expired, Blocked, Archived.
- Duplicate detection on creation (name+birthdate / ID / email / phone).
- **University mode:** link to SIS, auto-expire at graduation, faculty/department filters, bulk operations, guest/external membership (**allowed only when the tenant setting "Allow external members" is ON**, with its own plan and fee).
- Privacy: configurable retention of loan history (keep / anonymize after N days), export & erase member data (GDPR-style), consent log.

### 6.3 Circulation desk (the most-used screen — make it superb)
- **Checkout:** scan member card/ID (or search) → member banner (photo, name, plan, status, alerts: fines, expired, blocks, holds ready) → scan items rapidly → each row shows title, due date, result chip. Print/email/SMS **receipt**. Cancel/undo last scan.
- **Checkin:** scan item → instant result with **context alerts**: "Hold for Ali — place on hold shelf", "Overdue 5 days — fine 25,000 IRR", "Needs transit to Branch B", "Damaged? mark". Bulk return via continuous scanning; "return date override" for back-dated returns (permissioned + audited).
- **Renew** (single/all), **claim returned**, **mark lost** (with replacement-cost billing), **mark damaged**, **change due date** (permissioned).
- **Policy engine:** rules evaluated server-side, return structured denial reasons (`MEMBER_EXPIRED`, `LOAN_LIMIT_REACHED`, `ITEM_NOT_FOR_LOAN`, `HAS_BLOCKING_FINES`, `ITEM_ON_HOLD_FOR_OTHER`…) with localized text and **staff-override with permission + reason + audit**.
- **Calendars:** library open days/holidays (Jalali holidays + custom closures) — due dates skip closed days per policy.
- **Offline mode** (PWA): queue transactions locally with a clear "offline" banner, sync with conflict resolution.
- **Self-checkout kiosk mode:** touch-friendly, locked-down UI, idle reset, large buttons, optional RFID.

### 6.4 Holds (reservations)
Queue per title (and optionally per edition), pickup-location, hold-shelf lifetime, auto-promote next in queue, "title-level vs item-level", suspend/reactivate, patron & staff placement, expiry notifications, fulfillment report ("items to pull" / "holds ready").

### 6.5 Fines & payments
Fine types: overdue (per-day/per-hour, caps, grace, closed-day exclusion), lost item (cost + processing fee), damage, membership fee, replacement card. Ledger with debit/credit entries (never edit—only adjust), waive with reason, partial payments, receipts, **online payment** via gateway abstraction (Zarinpal/IDPay/Stripe), cash register session (open/close, daily totals), blocking thresholds.

### 6.6 Acquisitions & serials (Phase 4+)
Purchase suggestions from patrons → approval workflow → orders → receiving → auto-create items; vendors, budgets/funds, invoices. Serials: subscriptions, issue prediction, check-in of issues, claims, binding.

### 6.7 Digital & special collections (Phase 5)
E-book/PDF lending with DRM-light (expiring signed URLs), thesis/dissertation repository for universities (metadata, embargo, access levels), course reserves (instructor lists with short loan periods), **Interlibrary Loan** workflow.

### 6.8 Security, roles & audit
- **RBAC with permissions** (e.g., `catalog.edit`, `circulation.override`, `members.delete`, `fines.waive`, `settings.manage`, `reports.view`, `audit.view`), prebuilt roles (Owner, Admin, Head Librarian, Librarian, Circulation Clerk, Cataloger, Read-only, Auditor) + custom roles; **branch-scoped** permissions.
- **Audit log UI:** who/what/when/IP/device, before→after diff, filter/export, tamper-evident (hash chain) option. Envers is already in the POM — expose it.
- **Security hardening (OWASP ASVS L2):** CSP, HSTS, secure cookies (HttpOnly/SameSite) or hardened JWT storage (prefer HttpOnly refresh cookie + short-lived access token), CSRF where cookies are used, rate limiting (Bucket4j), brute-force lockout, input sanitization, file-upload validation, SQL-injection safe, IDOR checks (tests), password policy (min 12, breach check via k-anonymity HIBP optional, argon2/bcrypt), 2FA (TOTP), session revocation, security headers tests, dependency scanning (OWASP Dependency-Check / npm audit in CI), secret scanning, **STOMP/WebSocket authorization tests**.
- **Backups & DR:** scheduled DB + file backups (admin UI + CLI), one-click restore, verify-backup job; documented RPO/RTO.

### 6.9 Reports & analytics
Dashboard (configurable widgets): active loans, overdue (with amount), items available/total, new members, holds waiting, fines collected, **loans trend (Jalali months)**, top borrowed titles/authors/subjects, peak hours heatmap, collection growth, member activity, branch comparison. Report center: circulation, overdue, never-borrowed items, collection by subject/age, member statistics, financial (fines/fees/cash), staff activity, inventory results, lost/missing, holds. **Schedule & email reports**, export Excel/PDF/CSV, saved parameters, drill-down. All with Jalali/Gregorian per setting.

### 6.10 Notifications
Event-driven: due-soon, overdue (1st/2nd/3rd notice), hold ready, hold expiring, fines, card expiry, welcome, password reset, new arrivals digest, purchase-suggestion status. Channels: **email (templates, HTML + text), SMS (Kavenegar/Ghasedak/Melipayamak abstraction, Twilio), Web Push (PWA), in-app, Telegram/Bale/Eitaa bots (optional)**. Template editor (variables, preview, per-language), per-member preferences, delivery log with retry, quiet hours.

### 6.11 Settings center (replaces scattered config)
Library profile & branding (logo, colors, favicon), branches & hours & holidays, calendar & number formatting (Jalali/Gregorian, Persian/Latin digits, first day of week = Saturday default), loan policies, membership plans, fine rules, notification templates, registration mode, ID-field requirements, external-member toggle (university), scanner/devices, integrations, privacy/retention, license, backup, system health.

---

## 7. Scanner UX (explicit requirements)

1. **Camera ISBN/barcode scanner component** (shared across Add Book, Circulation, Inventory, Member card):
   - Live preview in a rounded viewport with **dimmed mask outside a central guide rectangle** and **four corner brackets**.
   - A **thin red horizontal scan line** (≈2 px, soft glow) animating up/down inside the guide box (CSS animation; paused/hidden when `prefers-reduced-motion`; becomes solid green + checkmark flash on successful decode).
   - **The decoder is restricted to the guide box region** (crop frame before decode) so the visual indicator truthfully represents the scanned area; guide shape adapts (wide rectangle for 1D barcodes/EAN-13/Code128, square for QR).
   - Controls: switch camera, torch (if supported), zoom slider (if supported), pause/resume, close; remembers last camera.
   - Feedback: beep (toggleable), vibration, success flash, duplicate-scan debounce, "unsupported / permission denied / no camera / insecure context" states with actionable help.
   - Fix the current **orange placeholder block** — show a proper loading spinner until the first frame, then the stream.
   - Supports EAN-13/ISBN (incl. 978/979 and EAN-5 add-on ignore), EAN-8, Code128, Code39, ITF, QR, DataMatrix. Validate ISBN checksum before accepting.
   - Performance: use native `BarcodeDetector` when available, fall back to ZXing (WASM/JS); target ≥ 15 fps decode on mid-range phones; test low light.
2. **Hardware scanners** (USB/Bluetooth/Wi-Fi keyboard-wedge): auto-detect via timing heuristics, configurable prefix/suffix/terminator, global "scan anywhere" capture on desk screens, ignore accidental typing, visual "scanner ready" indicator.
3. **RFID** (Phase 5): abstraction layer (WebHID/WebUSB or local agent) for 13.56 MHz HF library tags; bulk read for checkout/inventory; security-bit (EAS/AFI) toggle on check-in/out.
4. Every scan outcome is announced via `aria-live` and also visible.

---

## 8. Integrations & standards (competitive checklist)

- **Standards:** MARC21/UNIMARC import/export, Z39.50/SRU client (+ optional SRU server), OAI-PMH provider, **SIP2** server (for 3rd-party self-checkout, RFID, security gates), NCIP (optional), OpenURL, schema.org JSON-LD, COUNTER (e-resources, optional).
- **Identity:** local accounts, **OIDC/OAuth2, SAML 2.0, LDAP/Active Directory, CAS** (university SSO), Google/Microsoft login (optional), magic-link/OTP login for patrons.
- **University SIS sync:** scheduled CSV/API/LDAP import with mapping UI, dry-run and audit.
- **Public API:** documented REST + webhooks (loan.created, hold.ready, member.created…) + API keys with scopes/rate limits.
- **Payments:** Zarinpal, IDPay, NextPay (via interface), Stripe.
- **Messaging:** SMTP, SMS providers, Web Push (VAPID), Telegram/Bale/Eitaa bots.
- **Migration tools:** importers/mappers from Koha, Evergreen, generic Excel/CSV, MARC dumps, and common local Persian library software exports — wizard with validation report.
- **Hardware:** label printers (ZPL/ESC-POS/PDF fallback), receipt printers (thermal 58/80 mm), card printers (PDF card template), barcode scanners, RFID.
- **Google Books/Open Library/Wikidata** enrichment (respect ToS, cache, attribution).

---

## 9. Additional gaps the owner has not mentioned (agent: implement these too)

1. First-run **setup wizard** (library type: public/university, name, branding, branches, hours, calendar, owner account, demo data toggle).
2. **Demo data generator** (hundreds of realistic Persian + English titles, covers, members, loans, overdue cases, fines) for sales demos and e2e tests; one-click reset.
3. **Global search** across books/members/loans/barcodes in the staff shell.
4. **Notifications center** + real-time updates (WebSocket already present) — e.g., hold became ready, import finished.
5. **Help system:** in-app tour (first login), tooltips, link to docs, "what's new" modal per release, support bundle download (sanitized logs/config) for on-prem support.
6. **Data quality tools:** duplicate finder/merger for members, authors, books; broken-ISBN report; orphan cleanup.
7. **Accessibility features for patrons:** font-size control, high-contrast theme, dyslexia-friendly font option, screen-reader friendly OPAC.
8. **Events & news module** (reading clubs, workshops) with registration; **announcements banner**.
9. **Reading programs / gamification** (optional): badges, challenges.
10. **Branch & multi-library** support: inter-branch transit, per-branch hours/policies, consortium catalog.
11. **Item "bundles"/kits** (e.g., textbook + CD), equipment loans (laptops, projectors) with short-period slots.
12. **Room & seat booking** (study rooms) with calendar, check-in QR — a strong university selling point.
13. **Plagiarism-agnostic thesis repository** (metadata + PDF + embargo) for universities.
14. **Printable & digital forms:** membership agreement PDF, clearance letter (تسویه‌حساب) for graduating students.
15. **Legal/compliance:** privacy policy templates, cookie consent, data-processing docs, audit exports, Iranian regulatory-friendly hosting notes.
16. **Installer & ops:** Docker Compose + Helm chart, one-line install script, Windows service installer (many Iranian libraries run Windows servers), automatic update mechanism with migration pre-checks, health dashboard, log viewer.
17. **Performance at scale:** load tests (k6/Gatling) targeting 1M items / 200k members / 50 concurrent desk users with p95 < 300 ms for common reads.
18. **Disaster-safe import/undo** for every bulk operation.
19. **Rate/Review moderation tools**, abuse reporting, profanity filter (Persian).
20. **Documentation:** admin guide, librarian quick-start (with screenshots), API docs, on-prem install guide, security whitepaper, in-product video snippets — in Persian and English.
21. **Analytics opt-in** (privacy-respecting) to learn feature usage across SaaS tenants.
22. **Status page / uptime endpoint** and error reporting (Sentry-compatible, self-hostable).

---

## 10. Data model changes (summary — agent to detail via Flyway)

New/changed tables (indicative): `tenant`, `branch`, `location`, `work`, `edition`, `item`, `contributor`, `edition_contributor`, `subject`, `edition_subject`, `publisher`, `series`, `member`, `membership_plan`, `member_category`, `member_note`, `member_block`, `guardian`, `loan`, `loan_renewal`, `hold`, `hold_queue_event`, `fine`, `ledger_entry`, `payment`, `cash_session`, `calendar_closure`, `notification_template`, `notification_log`, `inventory_session`, `inventory_scan`, `import_batch`, `import_row_error`, `device`, `role`, `permission`, `role_permission`, `staff_user_role`, `license`, `setting`, `audit_log`, `webhook`, `api_key`, `job`, `room`, `room_booking`.
Migration of existing data: current "book" rows → `work` + `edition` + N generated `item` rows (using the old "copy count"), generating unique item barcodes; existing loans re-pointed to an item.

---

## 11. Non-functional requirements
- **Security:** Section 6.8. Pen-test checklist + automated ZAP baseline scan in CI.
- **Performance:** public pages LCP < 2.5 s; API p95 < 300 ms (reads) / < 600 ms (writes) at target scale.
- **Reliability:** idempotent circulation endpoints (idempotency keys), retries, graceful degradation, zero-downtime migrations where possible.
- **Accessibility:** WCAG 2.2 AA, tested.
- **Browser support:** last 2 versions of Chrome/Edge/Firefox/Safari; iOS/Android mobile browsers; installable PWA.
- **Localization:** fa + en complete; RTL/LTR; Jalali + Gregorian; digits setting; translation keys, no hard-coded strings.
- **Maintainability:** modular code, ≥ 80 % unit coverage on domain/policy code, architectural tests (ArchUnit), CI pipeline (build, lint, typecheck, unit, e2e, a11y, security scan, container build).
- **Docs & licensing hygiene:** `THIRD_PARTY.md`, SBOM (CycloneDX) generated in CI.

---

## 12. Testing & quality gates

- **Backend:** unit tests for policy engine/fines/holds; integration tests with Testcontainers (MySQL); security tests (authz matrix per endpoint & role, tenant isolation, IDOR); concurrency tests for checkout/return; migration tests (old schema → new).
- **Frontend:** Vitest for components/services; Playwright e2e for: register/login/reset, add book via ISBN, add copies, add member, checkout/return/renew, holds lifecycle, fines payment, Excel import with errors, scanner wizard (with fake device), inventory, role-restricted access; run in **light + dark, RTL, desktop + mobile viewports**; axe-core on every route; visual snapshots.
- **Manual QA script** in `docs/QA_CHECKLIST.md`.
- CI must fail on: lint errors, type errors, failing tests, axe critical/serious violations, vulnerable dependencies (high/critical), bundle budget breaches.

---

## 13. Immediate bug/UX fix list (quick wins — do these in Phase 0/1)

1. Replace infinite "loading…" with skeleton/empty/error+retry on Home, Catalog, Categories.
2. Register: never-disabled submit + field-level messages + password checklist + show/hide toggles (both fields) + verification flow.
3. Login: brand-consistent button, no default credentials, working forgot-password.
4. Reservation modal: no pristine-state errors, correct message placement, remove stray "ثبت" tooltip.
5. Dashboard: real numbers, Jalali month labels, remove stray "(" glyph, empty-state design.
6. Dark mode: fix invisible headings on Staff accounts & Input devices, user-menu contrast, helper text contrast; add automated contrast tests.
7. Typo "SBN-13" → "ISBN-13" and review all Persian microcopy.
8. Favicon/app icon/title consistency.
9. Camera scanner: replace orange block with real viewfinder + red scan line + decode-region cropping.
10. Remove developer jargon from Input devices page.
11. Unify button palette and spacing across all admin pages.
12. Convert free-text fields (membership type, language, publisher, subject, author) to structured pickers.

---

## 14. Delivery phases (execute in order)

**Phase 0 — Foundation (audit & plumbing):** audit docs; CI; lint/typecheck green; design tokens + component library skeleton; i18n infra; problem-details errors; Flyway baseline; OpenAPI client generation; test infra (Testcontainers, Playwright, axe); setup wizard skeleton; remove default credentials.

**Phase 1 — Core product (must be shippable):** new catalog model (Work/Edition/Item) + migration; structured authors/subjects/publishers; members + plans; circulation desk with policy engine, renewals, fines (basic), receipts; holds queue; RBAC + audit UI; settings center; redesigned admin shell + all admin screens; scanner component + devices wizard; Excel/CSV/MARC import-export with error reports; OPAC home/search/detail; member portal basics; notifications (email + in-app); dashboard & core reports; dark mode & a11y pass; demo data.

**Phase 2 — Commercial readiness:** licensing system + vendor key tool; multi-tenant SaaS & plans; branding per tenant; online payments; SMS & push; 2FA; session management; backups/restore; Docker/installer/updates; observability; docs (fa/en); QA hardening; performance tuning with load tests.

**Phase 3 — University & enterprise:** SSO (OIDC/SAML/LDAP/CAS), SIS sync, member categories + external-member toggle, course reserves, thesis repository, room booking, multi-branch/transit, SIP2 server, Z39.50/SRU, OAI-PMH, webhooks & API keys, advanced reports + scheduled delivery.

**Phase 4 — Differentiators:** offline-first desk PWA, RFID, self-checkout kiosk, acquisitions & serials, ILL, recommendations, events/news, gamification, Telegram/Bale bots, migration wizards from other systems, accessibility extras.

**Phase 5 — Polish & launch:** full visual QA light/dark/mobile, copywriting pass, onboarding tours, sales demo environment, security review/pen-test fixes, release notes, pricing-ready edition flags.

---

## 15. Acceptance criteria for "done"

- A first-time librarian can: finish the setup wizard, add a book by scanning an ISBN with a phone camera (red scan line visible), print labels for 3 copies, register a member with a printed/digital card, check out two items by scanning, receive a due-date receipt, and return one — **all without reading documentation**.
- Every screen has loading, empty, error, and success states; works in light/dark, RTL/LTR, desktop/tablet/mobile; passes axe with zero critical/serious issues.
- No page contains developer jargon, English leftovers, or inconsistent styles.
- All circulation edge cases (limits, expired member, fines, holds, lost, damaged, back-dated return, renewal limits) are covered by automated tests.
- Tenant isolation, authorization matrix, and STOMP/WebSocket security are verified by automated tests.
- A university tenant can enable SSO + external-member policy; a public-library tenant has none of the university fields visible.
- On-prem install from the Docker bundle works in < 15 minutes using only the install guide, with a valid license file; invalid/expired license behaves as specified without data loss.
- Demo environment seeded and impressive on first view; investor-ready screenshots/video flows are possible without manual data fixing.
- All docs, changelog, third-party list, and SBOM exist.

---

## 16. Final notes to the agent
- Prefer **simple, boring, reliable** solutions over clever ones; polish the 20 % of screens used 80 % of the time (circulation desk, catalog search, book detail, member profile, dashboard).
- When you add a feature, add its **settings, permissions, audit events, notifications, reports, i18n keys, docs, and tests** in the same change.
- Keep the product **competitive on four axes:** (1) UX beauty & speed, (2) completeness vs. Koha/Alma/Sierra/Evergreen, (3) Persian-first quality (Jalali, RTL, Persian search), (4) easy deployment & licensing.
- If you discover additional defects or missing capabilities beyond this document, **fix them and log them** in `docs/CHANGELOG.md` and `docs/DECISIONS.md`.
