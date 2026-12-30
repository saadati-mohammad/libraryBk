# بک‌اند سامانه مدیریت کتابخانه | libraryBk

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-green?logo=springboot&logoColor=white)
[![CI](https://github.com/saadati-mohammad/libraryBk/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/saadati-mohammad/libraryBk/actions/workflows/ci.yml)

API و منطق سمت سرور برای [رابط وب LibraryUI](https://github.com/saadati-mohammad/LibraryUI). این سرویس احراز هویت و نقش‌ها، کتاب‌ها، اعضا، امانت، رزرو، گفت‌وگو، پیوست فایل، ورود Excel، جست‌وجوی metadata کتاب و جلسهٔ موقت اسکنر موبایل را مدیریت می‌کند.

> **شروع سریع توسعه:** JDK 21 را نصب کنید، `mvnw` را اجرا کنید؛ API روی `http://localhost:8079` و مستندات OpenAPI در `/swagger-ui.html` در دسترس است. پروفایل توسعه از H2 حافظه‌ای و Flyway استفاده می‌کند.

## فهرست

- [وضعیت واقعی و نکات مهم](#وضعیت-واقعی-و-نکات-مهم)
- [قابلیت‌ها و ارتباط با رابط](#قابلیت‌ها-و-ارتباط-با-رابط)
- [پیش‌نیازها و اجرای محلی](#پیش‌نیازها-و-اجرای-محلی)
- [راه‌اندازی و تنظیمات](#راه‌اندازی-و-تنظیمات)
- [پروفایل‌ها و دیتابیس](#پروفایل‌ها-و-دیتابیس)
- [حساب، نقش و احراز هویت](#حساب-نقش-و-احراز-هویت)
- [بازیابی گذرواژه](#بازیابی-گذرواژه)
- [تأیید ایمیل و دعوت کارکنان](#تأیید-ایمیل-و-دعوت-کارکنان)
- [API و قراردادهای کلیدی](#api-و-قراردادهای-کلیدی)
- [اسکن کتاب و جفت‌سازی موبایل](#اسکن-کتاب-و-جفت‌سازی-موبایل)
- [فایل‌ها، پشتیبان‌گیری و نگهداری](#فایلها-پشتیبانگیری-و-نگهداری)
- [توسعه، CI و آزمون](#توسعه-ci-و-آزمون)
- [امنیت و نکات عملیاتی](#امنیت-و-نکات-عملیاتی)
- [محدودیت‌ها و کارهای باقی‌مانده](#محدودیتها-و-کارهای-باقی‌مانده)
- [رفع اشکال](#رفع-اشکال)

## وضعیت واقعی و نکات مهم

> همه کارهای بک‌اند (به‌روزرسانی پس از آخرین پاس تست/دیباگ: ۱۴ دسامبر ۲۰۲۶) در یک چک‌لیست پیگیری می‌شوند: [`docs/CHECKLIST.md`](docs/CHECKLIST.md). این فایل منبع وضعیت کارهاست.

- **اعتبارسنجی این شاخه:** در این دور، تست‌ها، Build، CI، Playwright و deploy اجرا نشده‌اند. تست‌های واحد متناظر با اصلاحات جدید نوشته شده‌اند اما تا اجرای آن‌ها هیچ ادعای compile، سبز بودن یا آمادگی انتشار مطرح نیست. نتایج CI قدیمی، وضعیت فعلی این شاخه را اثبات نمی‌کنند.
- **Dependency scan:** workflow شامل مرحلهٔ OWASP dependency-check و suppression است؛ اجرای تازهٔ آن روی شاخهٔ کاری فعلی در این دور انجام نشده و نتیجهٔ امنیتی جدیدی ثبت نشده است.
- **وضعیت چک‌لیست:** ۱۲۹ مورد کل؛ ۸۰ انجام‌شده، ۲۵ ناقص، ۲۰ انجام‌نشده و ۴ نیازمند تأیید. آیتم‌هایی که فقط اسکلت، stub یا اتصال ناقص دارند Done محسوب نشده‌اند؛ جزئیات و شواهد هر ردیف در `docs/CHECKLIST.md` است.
- **Deploy:** merge به `master` به معنی deploy خودکار/فعال روی Render نیست. وضعیت واقعی Render (env، DB، SMTP، نسخه مستقر) باید جداگانه بررسی شود.
- **قرارداد فرانت:** flag مربوط به `scannerIdempotency` در فرانت تا deploy واقعی بک‌اند سازگار و تست integration روشن نشود باید `false` بماند.
- **Production safety:** تست تغییردهنده/مخرب را روی production یا preview متصل به دیتابیس واقعی اجرا نکنید. migration/backup/restore/rollback را قبل از اعمال روی داده واقعی در staging بررسی شود.
- **پیش‌فرض‌های امن production:** ثبت‌نام عمومی و بازیابی گذرواژه در production پیش‌فرض خاموش‌اند (`MEMBER_REGISTRATION_ENABLED=false`, `PASSWORD_RESET_ENABLED=false`). جریان تأیید ایمیل و دعوت کارکنان پیاده شده، اما تحویل واقعی نیازمند SMTP معتبر و آزمون staging است؛ CAPTCHA، رضایت نسخه‌دار و برخی کنترل‌های ضدسوءاستفاده همچنان باز هستند.
- **محدودیت محیط اجرا:** اجرای تست محلی در sandbox ممکن نبود؛ معیار این پاس نتیجه CI (H2/MySQL سبز) + رفع خطاهای کشف‌شده بوده است.

## قابلیت‌ها و ارتباط با رابط

```mermaid
flowchart LR
  User[کاربر: مرورگر یا PWA موبایل] --> UI[LibraryUI / Angular]
  UI -->|REST و WebSocket| API[libraryBk / Spring Boot]
  Phone[دوربین یا بارکدخوان گوشی] -->|جلسه موقت اسکن| API
  API -->|توسعه و آزمون| H2[(H2)]
  API -->|استقرار پایدار| MySQL[(MySQL)]
  API --> Mail[SMTP برای تأیید عضو، دعوت کارکنان و بازیابی رمز]
```

ماژول‌های اصلی:
- احراز هویت JWT، نقش‌های `ADMIN`/`LIBRARIAN`/`MEMBER`، ثبت‌نام عضو (در صورت فعال‌سازی)، بازیابی گذرواژه.
- کتاب و کاتالوگ عمومی فقط‌خواندنی (`/api/public/**`)، جزئیات/کاور کتاب، دسته‌بندی‌های عمومی.
- اعضا، گردش امانت و رزرو (کارمند و پنل عضو).
- داشبورد، فایل/پیام، واردسازی Excel (preview/import)، جست‌وجوی metadata کتاب.
- مدیریت دستگاه‌های ورودی و جلسهٔ کوتاه‌مدت اسکنر موبایل.

جزئیات UI/UX و مسیرهای رابط در [README فرانت‌اند](https://github.com/saadati-mohammad/LibraryUI) و سندهای محصول است.

## پیش‌نیازها و اجرای محلی

- JDK 21.
- Maven Wrapper پروژه موجود است (`mvnw`/`mvnw.cmd`). بار اول ممکن است برای دریافت Maven/dependency به اینترنت نیاز باشد.

### Windows PowerShell

```powershell
cd C:\path\to\libraryBk
.\\mvnw.cmd spring-boot:run
```

### Linux / macOS

```bash
cd /path/to/libraryBk
chmod +x mvnw  # در صورت نیاز، فقط بار اول
./mvnw spring-boot:run
```

- API: `http://localhost:8079` (تغییر با `SERVER_PORT`).
- Swagger UI: `http://localhost:8079/swagger-ui.html`.
- OpenAPI JSON: `http://localhost:8079/v3/api-docs`.
- H2 Console: `http://localhost:8079/h2-console`؛ فقط برای توسعه محلی و وقتی `H2_CONSOLE_ENABLED=true` است. در production خاموش نگه دارید.
- اجرای فرانت‌اند: مخزن [LibraryUI](https://github.com/saadati-mohammad/LibraryUI) را روی پورت `4200` اجرا کنید. proxy توسعه، `/api` و `/ws-chat` را به این سرویس می‌فرستد.

دیتابیس H2 پیش‌فرض (`jdbc:h2:mem:librarydb;`) حافظه‌ای است و با توقف برنامه از بین می‌رود؛ از آن برای داده واقعی استفاده نکنید.

## راه‌اندازی و تنظیمات

تنظیمات از متغیرهای محیطی خوانده می‌شوند. قالب کامل در [`.env.example`](.env.example) قرار دارد؛ secret واقعی را فقط در secret manager/متغیر محیطی اجرا قرار دهید. Spring Boot فایل `.env` را خودکار بارگذاری نمی‌کند.

### نمونه اجرای محلی (PowerShell)

```powershell
$env:SPRING_PROFILES_ACTIVE = 'development'
$env:APP_ADMIN_USERNAME = 'admin'
$env:APP_ADMIN_PASSWORD = 'Choose-a-unique-long-password'
$env:APP_ADMIN_EMAIL = 'admin@example.org'
.\\mvnw.cmd spring-boot:run
```

تغییر رمز seed از طریق متغیر محیطی فقط وقتی مدیر اولیه ساخته نشده اعمال می‌شود. برای حساب موجود از مدیریت حساب‌ها یا فرایند بازیابی استفاده کنید.

| متغیر | کاربرد | پیش‌فرض/نکته |
| --- | --- | --- |
| `SERVER_PORT` | پورت HTTP | `8079` |
| `SPRING_PROFILES_ACTIVE` | پروفایل فعال | `development` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | اتصال دیتابیس | H2 حافظه‌ای در توسعه؛ در production باید صریح تنظیم شوند |
| `JPA_DDL_AUTO`, `JPA_DIALECT`, `FLYWAY_ENABLED` | schema/migration | `validate` + Flyway فعال؛ schema را با Flyway مدیریت کنید |
| `JWT_SECRET`, `JWT_EXPIRATION` | امضای JWT و TTL (ثانیه) | در production secret قوی و حداقل ۳۲ بایت لازم است؛ پیش‌فرض TTL `86400` |
| `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD`, `APP_ADMIN_EMAIL` | مدیر اولیه | فقط در دیتابیس خالی seed می‌شود؛ در production اجباری |
| `MEMBER_REGISTRATION_ENABLED` | ثبت‌نام عمومی عضو | در production پیش‌فرض `false` |
| `PASSWORD_RESET_ENABLED`, `PUBLIC_APP_URL` | بازیابی گذرواژه | در production پیش‌فرض `false`؛ لینک reset با `PUBLIC_APP_URL` ساخته می‌شود |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | SMTP بازیابی | برای تحویل واقعی ایمیل لازم |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | امنیت SMTP | برای استقرار امن روشن نگه دارید |
| `CORS_ALLOWED_ORIGINS`, `WS_ALLOWED_ORIGINS` | مبدأهای مجاز REST/WebSocket | مبدأ دقیق رابط؛ از wildcard غیرضروری پرهیز کنید |
| `UPLOAD_DIR`, `UPLOAD_MAX_FILE_SIZE` | فایل پیوست | مسیر پایدار و خارج از web root عمومی |
| `CLEANUP_ENABLED`, `CLEANUP_CRON` | پاکسازی فایل ناقص/قدیمی | cron شش‌فیلدی Spring |
| `RESERVATION_EXPIRE_CRON`, `LOAN_OVERDUE_CRON` | jobهای امانت/رزرو | روزانه؛ قابل تنظیم |
| `OPEN_LIBRARY_BASE_URL`, `GOOGLE_BOOKS_BASE_URL`, `GOOGLE_BOOKS_API_KEY` | metadata کتاب | اختیاری و best-effort |
| `H2_CONSOLE_ENABLED` | کنسول H2 | فقط توسعه |
| `APP_LICENSE_ENABLED`, `APP_LICENSE_KEY` | دروازه مجوز اختیاری | پیش‌فرض خاموش |
| `IMPORT_MAX_ROWS` | سقف ردیف import | محدودیت پردازش فایل |
| `APP_SECURITY_RATE_LIMIT_*` | نرخ‌محدودسازی auth/device | مقادیر پیش‌فرض محافظه‌کارانه؛ پشت proxy باید واقعی‌بودن IP بررسی شود |

> متغیرهای دقیق‌تر را از `.env.example` و کلاس‌های config/service بخوانید؛ اگر مقداری در محیط اجرا override شده باشد، همان مقدار مبناست.

## پروفایل‌ها و دیتابیس

| پروفایل | دیتابیس و کاربرد |
| --- | --- |
| `development` | H2 حافظه‌ای، مناسب توسعه محلی |
| `test` | H2 جداگانه؛ اجرای migrationهای Flyway و اعتبارسنجی schema توسط Hibernate |
| `production` | MySQL پایدار؛ بدون fallback به H2 |

Flyway مالک schema است و Hibernate با `ddl-auto=validate` فقط سازگاری entityها را بررسی می‌کند. migration اجراشده را ویرایش نکنید؛ migration جدید اضافه کنید. مسیرهای migration:
- `src/main/resources/db/migration/h2`
- `src/main/resources/db/migration/mysql`

ارتقا را ابتدا روی محیط staging/backup اجرا کنید.

نمونه اجرای production (مقادیر نمونه‌اند):

```bash
SPRING_PROFILES_ACTIVE=production \\
DB_URL='jdbc:mysql://db-host:3306/library?useSSL=true&serverTimezone=UTC' \\
DB_USERNAME='library_app' DB_PASSWORD='<secret>' \\
JPA_DIALECT='org.hibernate.dialect.MySQLDialect' \\
JWT_SECRET='<at-least-32-random-bytes>' \\
APP_ADMIN_USERNAME='library-admin' APP_ADMIN_PASSWORD='<unique-secret>' \\
APP_ADMIN_EMAIL='admin@example.org' \\
CORS_ALLOWED_ORIGINS='https://app.example.com' \\
WS_ALLOWED_ORIGINS='https://app.example.com' \\
PUBLIC_APP_URL='https://app.example.com' \\
./mvnw -B spring-boot:run
```

## حساب، نقش و احراز هویت

- سیاست امنیتی API به‌صورت پیش‌فرض deny-by-default است. برای مسیر محافظت‌شده، ابتدا `POST /api/auth/login` و سپس ارسال `Authorization: Bearer <token>`.
- اولین مدیر فقط وقتی جدول حساب کارکنان خالی است از `APP_ADMIN_*` ساخته می‌شود.
- رمز عبور با BCrypt ذخیره می‌شود؛ رمز خام قابل بازیابی نیست.
- تغییر نقش/غیرفعال‌سازی با نسخهٔ احراز هویت (`authVersion`) در درخواست‌های بعدی اعمال می‌شود؛ توکن قدیمی پس از تغییر نسخه معتبر نخواهد بود.
- احراز هویت WebSocket در CONNECT با JWT انجام می‌شود؛ هویت فرستنده از principal معتبر گرفته می‌شود.
- endpointهای پیام/فایل بر اساس مشارکت/مالکیت محدود می‌شوند (جلوگیری از IDOR).

### قرارداد ورود

- `POST /api/auth/login` بدنه: `{ "username": "...", "password": "..." }`
- پاسخ موفق: `{ "token": "...", "username": "...", "role": "ADMIN|LIBRARIAN|MEMBER", "expiresInSeconds": 86400 }`
- اعتبارنامهٔ نادرست: `401` با پیام خطای عمومی (بدون افشای اینکه نام کاربری وجود دارد یا خیر).
- نبود/انقضای/بی‌اعتباری token: `401` از لایهٔ امنیت.

نمونه:

```bash
curl -X POST http://localhost:8079/api/auth/login \\
  -H 'Content-Type: application/json' \\
  -d '{"username":"admin","password":"<password>"}'
```

## بازیابی گذرواژه

- `POST /api/auth/forgot-password` با `{ "email": "..." }` پاسخ عمومی می‌دهد.
- `POST /api/auth/reset-password` با `{ "token": "...", "password": "..." }` رمز را تغییر می‌دهد (حداقل طول طبق DTO).
- در پیاده‌سازی فعلی:
  - بررسی پیکربندی SMTP/URL قبل از lookup انجام می‌شود تا خطای پیکربندی برای ایمیل موجود/ناموجود پاسخ متفاوت ایجاد نکند.
  - در خطای ارسال SMTP، پاسخ عمومی برگردانده می‌شود تا oracle وضعیت حساب ایجاد نشود.
  - توکن جدید قبل از ارسال SMTP در دیتابیس commit می‌شود تا لینک ارسال‌شده به‌خاطر rollback بعد از ارسال نامعتبر نشود؛ در صورت شکست ارسال، توکن تحویل‌نشده حذف می‌شود و توکن‌های قبلیِ هنوز معتبر حفظ می‌شوند.
  - توکن یک‌بارمصرف است، hash آن ذخیره می‌شود، انقضا دارد (۲۰ دقیقه) و redeem با lock انجام می‌شود.
- ریسک باقی‌مانده: ارسال SMTP و commit دیتابیس اتمیک نیستند (outbox واقعی نداریم)، تایمینگ پاسخ می‌تواند متفاوت باشد، و تحویل واقعی ایمیل خارج از کنترل API است. مانیتورینگ SMTP و آزمون staging ضروری است.

## تأیید ایمیل و دعوت کارکنان

پیکربندی SMTP، متغیرهای محیطی، endpointها، زمان انقضا، پاسخ‌های خطا و محدودیت‌های تحویل در [راهنمای راه‌اندازی ایمیل](docs/AUTH_EMAIL_SETUP.md) ثبت شده است.

- تأیید ایمیل عضو: لینک/کد یک‌بارمصرف با انقضای ۲۰ دقیقه؛ فقط digest ذخیره می‌شود.
- دعوت کارکنان: لینک یک‌بارمصرف ۴۸ساعته؛ توکن خام در پاسخ مدیریتی نمایش داده نمی‌شود و فرد دعوت‌شده رمز خود را انتخاب می‌کند.
- تا تأیید SMTP در staging، ارسال واقعی را فعال/تأییدشده فرض نکنید. ثبت‌نام عمومی production خاموش است و در صورت فعال‌سازی باید `REGISTRATION_REQUIRE_VERIFIED_EMAIL=true` باقی بماند.
## API و قراردادهای کلیدی

مرجع دقیق schema در Swagger/OpenAPI است. نکات مهم قرارداد فعلی:

| گروه | مسیر | نکته |
| --- | --- | --- |
| Auth | `/api/auth/login`, `/register`, `/forgot-password`, `/reset-password`, `/email-verification/request`, `/email-verification/verify` | تأیید ایمیل یک‌بارمصرف؛ ثبت‌نام production پیش‌فرض خاموش |
| Staff invitation | `/api/admin/staff-invitations`, `/api/auth/staff-invitations/accept` | ارسال دعوت فقط توسط مدیر؛ پذیرش عمومی با ساخت حساب توسط دعوت‌شونده |
| Public catalog | `/api/public/books`, `/api/public/books/{id}`, `/api/public/books/{id}/cover`, `/api/public/categories` | فقط‌خواندنی؛ `sort=relevance` برای جست‌وجوی متنی پشتیبانی می‌شود |
| Books/editions (staff) | `/api/book/**` (alias: `/api/editions/**`) | CRUD manifestation/edition، کاور، فیلتر و sort امن (فقط فیلدهای مجاز). فیلدهای additive: `workId`, `workTitle` در DTO؛ پارامتر اختیاری `workId` برای لینک به Work. |
| Works (staff) | `/api/works/**` | مدل Work/Edition/Item: CRUD اثر فکری + `/api/works/{id}/editions` + `/api/works/{id}/items`. |
| Members/loans/reservations | `/api/person/**`, `/api/loan/**`, `/api/reservations/**` | گردش امانت و رزرو کارکنان |
| Member account | `/api/account/**` | پروفایل/امانت/رزرو عضو احراز هویت‌شده |
| Dashboard/import | `/api/dashboard/**`, `/api/excel-import/**` | preview/import کتاب و اعضا |
| Devices/scanner | `/api/admin/input-devices/**`, `/api/device-inputs/{id}/heartbeat`, `/api/book/scanner-sessions/**`, `/api/phone-scanner/sessions/{id}/scans` | دستگاه/heartbeat و جلسهٔ موقت اسکن |
| Renew/fines/plans/items/reports | `/api/loan/{id}/renew`, `/api/fines/**`, `/api/admin/membership-plans/**`, `/api/book-items/**` (alias: `/api/items/**`), `/api/reports/summary` | تمدید، جریمه/پرداخت، پلن عضویت، نسخهٔ فیزیکی (Item)، گزارش خلاصه |
| Notifications/settings/audit/RBAC | `/api/notifications/**`, `/api/admin/settings/**`, `/api/admin/audit-events/**`, `/api/admin/role-permissions/**`, `/api/search` | اعلان کاربر، تنظیمات کلید/مقدار، لاگ audit، نگاشت permission، جست‌وجوی ساده کارکنان |

### قراردادهای مورد استفادهٔ فرانت

- **Catalog:** لیست عمومی صفحه‌بندی‌شده با `q`, `subject`, `sort` (`id,desc` یا `relevance`)، جزئیات کتاب عمومی و کاور جداگانه.
- **Pagination/Sort:** اندازه صفحه محدود می‌شود (`PageableFactory`, `spring.data.web.pageable.max-page-size=100`). sort نامعتبر با 400 رد می‌شود.
- **Errors:** پاسخ خطا JSON (`ApiResponse.error(...)`) است؛ 401/403/404/409/400/429/503 بر اساس نوع خطا برگردانده می‌شود.
- **Dates:** API تاریخ‌ها را به‌صورت ISO (`yyyy-MM-dd` / ISO datetime) می‌گیرد/برمی‌گرداند (Gregorian). تبدیل Jalali/نمایش فارسی مسئولیت فرانت است.
- **Roles:** مسیرهای ادمین/کتابدار/عضو در `SecurityConfig` تفکیک شده‌اند.

## اسکن کتاب و جفت‌سازی موبایل

- `POST /api/book/scanner-sessions` (کارمند احراز هویت‌شده): ساخت جلسهٔ کوتاه‌مدت.
- `GET /api/book/scanner-sessions/{id}/scans?afterSequence=...` (مالک جلسه): دریافت اسکن‌های جدید.
- `DELETE /api/book/scanner-sessions/{id}` (مالک جلسه): بستن جلسه.
- `POST /api/phone-scanner/sessions/{id}/scans` (public + pairing token): ارسال بارکد ISBN از گوشی.

نکات امنیت/قرارداد:
- اسکنر گوشی برای ارسال اسکن به JWT کارکنان نیاز ندارد؛ اما pairing token تصادفی و کوتاه‌مدت لازم است.
- اگر دستگاه ثبت‌شده استفاده می‌شود، `deviceId` و `deviceToken` باید با هم ارسال شوند و اعتبارسنجی می‌شوند.
- `submissionId` اختیاری (UUIDv4) برای idempotency در همان جلسه پشتیبانی می‌شود. تکرار همان `submissionId` با همان ISBN همان acknowledgement را برمی‌گرداند؛ استفادهٔ همان `submissionId` برای ISBN متفاوت `409` می‌دهد.
- شناسه‌ها و صف اسکن در حافظهٔ همان فرایند هستند؛ بعد از restart/expiry/close یا در استقرار چندنمونه‌ای تضمین exactly-once/durable وجود ندارد. برای multi-replica به shared store/idempotency persistence نیاز است.
- فرانت فعلی flag `scannerIdempotency` را پیش‌فرض خاموش نگه داشته است. بعد از deploy واقعی بک‌اند سازگار و تست یکپارچه، می‌توان آن را فعال کرد.

## فایل‌ها، پشتیبان‌گیری و نگهداری

- `UPLOAD_DIR` را روی مسیر پایدار، محدود و خارج از دسترس وب‌سرور عمومی قرار دهید.
- برای backup واقعی باید هم دیتابیس MySQL و هم پوشهٔ فایل‌های پیوست را نسخه‌پشتیبان گرفت و restore را تمرین کرد.
- حذف کتاب/عضو soft-delete است؛ سابقهٔ گردش حفظ می‌شود. حذف فایل پیوست رفتار جداگانه دارد.
- import/export Excel شامل preview و import است؛ خطاهای ردیفی/محدودیت اندازه و ردیف باید در UI/API بررسی شوند. خروجی گزارش جامع محصول هنوز کامل نیست.

## توسعه، CI و آزمون (CI/CD)

### چه چیزی کجا اجرا می‌شود

**محلی (فقط دروازه‌های سبک؛ بدون دیتابیس سنگین):**

```bash
./mvnw -q compile            # سریع؛ فقط ساختار
./mvnw checkstyle:check      # با google_checks (غیرخط‌زننده)
```

> تست‌های کامل، `verify`، بسته‌بندی و هر کاری سنگین ⬅️ همه‌اش در GitHub Actions است. مقدار محلی = کامپایل/فحص سریع فقط.

**CI — GitHub Actions (workflow: `.github/workflows/ci.yml`):**

- **Triggers:** `push` و `pull_request` به `master`/`main` + `workflow_dispatch` (دستی از Actions → Run workflow) + هفته‌ای (`0 4 * * 1` — canary خطیرات محیط/وابستگی).
- **Concurrency:** `ci-{workflow}-{ref}`؛ فقط روی branch فعلی cancel می‌شوند (merge روی master اجرا نمی‌شود/متوقف نمی‌شود).
- **Permissions:** `contents: read` — بدون `contents: write` (هیچ comment خودکار روی commit).
- **Jobs:** `detect-changes` (صرفاً PRهای مستندات‌محور؛ gate همچنان check reports می‌دهد) → `build-h2` (تست + JaCoCo روی H2) → `build-mysql` (تست MySQL 8) → `owasp` (scan وابستگی‌ها، `continue-on-error`، CVSS >= 8) → `gate` (If H2/MySQL یا هر اجباری fail/cancel/timed_out شود → gate قرمز می‌شود). هر job صراتاً timeout دارد؛ هر Maven step با `tee ci-logs/*.log` لاگ دقیق می‌نویسد.
- **فرایند خطا:** در صورت failure: ::error annotations + step summary (`### CI failure annotations`) + artifact `ci-tool-logs` (لاگ کامل، retention 7 روز).
- **گزارش‌های آزمونی:** artifact `surefire-reports-h2` / `surefire-reports-mysql` (`if: always()`).
- **همتبرو (hermetic):** H2 حافظه‌ای + Flyway + `ddl-auto=validate`؛ mail health check غیرفعال در پروفایل `test`؛ هیچ SMTP/network واقعی در تست.
- **بررسی count چک‌لیست:** `node scripts/verify-checklist-counts.mjs` — اگر جمع کل در `docs/CHECKLIST.md` از تعداد ردیف‌ها اختلاف داشته باشد، CI می‌شکند.
- **اجرای محلی تست الزامی نیست** (در sandbox فقط compile/فحص امکان‌پذیر است).

**CD — بررسی deploy (workflow: `.github/workflows/deploy.yml`):**

- فقط پس از merge به `master` (`push`) اجرا می‌شود — هرگز در `pull_request`/fork.
- `scripts/poll-render-deploy.mjs` با `RENDER_SERVICE_ID` + `RENDER_API_KEY` (Actions secrets) برای SHA جاری commit، تا حدود ۱۰ دقیقه (۳۰ ثانیه فاصله) بررسی می‌کند که deploy در Render انجام شده یا خیر. **Fail-loud** در صورت خطای deploy / پاسخ HTTP ✗؛ و summary با sha/deploy id/status/URL/timestamp.
- نسبت به Render git integration است: deploy خودش host-side در GitHub → Render انجام می‌شود؛ workflow فقط تأیید می‌کند.

**پیکربندی دستی (برای مالک ریپو):**
- Settings → General: فعال کردن «Automatically delete head branches».
- Settings → Branches (ruleset روی `master`): PR + status checks اجباری = job‌های CI (`CI gate` و `Build & Test (H2, Java 21)` / `Build & Test (MySQL 8, Java 21)`).
- Settings → Secrets and variables → Actions: `RENDER_SERVICE_ID` (variable، نه secret) + `RENDER_API_KEY` (secret؛ هرگز در log/summary نشتی ندارد).
- تنظیم branch protection روی کانفیگ از Render (auto-deploy) جداگانه.

**خواندن خطاها (ترتیب‌عادی):**
1. annotations (`::error`) — فایل + خطا.
2. step summary — `### CI failure annotations` (markdown).
3. artifact `ci-tool-logs` (لاگ کامل failure step).
4. `surefire-reports-*` (آزمون‌های ناموفق).

> هر ادعای «سبز» بدون run URL قابل تأیید نیست؛ همیشه به Actions tab مراجعه کنید.

## امنیت و نکات عملیاتی

- HTTPS، secret قوی JWT، رمز مدیر قوی، CORS محدود، و SMTP امن را اجباری کنید.
- H2 console، SQL debug، و secret توسعه را در production استفاده نکنید.
- نرخ‌محدودسازی احراز هویت/دستگاه در حافظهٔ فرایند و مبتنی بر `remoteAddr` است؛ پشت proxy/NAT/چند replica باید Trust Proxy و محدودسازی لبه (gateway/WAF/CDN) هم پیکربندی شود.
- تأیید مالکیت ایمیل و دعوت یک‌بارمصرف کارکنان در کد پیاده شده‌اند؛ با این حال CAPTCHA، رضایت نسخه‌دار، Outbox پایدار و محدودسازی توزیع‌شده هنوز تکمیل نشده‌اند. فعال‌سازی عمومی تا تکمیل سیاست‌ها و آزمون SMTP در staging انجام نشود.
- Swagger/H2 را در production عمومی نگذارید مگر با سیاست دسترسی مشخص.

## محدودیت‌ها و کارهای باقی‌مانده (شفاف)

این مخزن backend محصول کامل نهایی نیست؛ وضعیت زیر واقعی است:

### پیاده‌شده/پایه (در کد)
- Auth/JWT، نقش‌های پایه، reset password hardening، throttling عمومی auth، قراردادهای اصلی کاتالوگ/loan/reservation.
- پایه additive برای تمدید امانت، fines/payments، membership plan، book item، notification، app setting، audit event، role-permission store، گزارش خلاصه و سرچ ساده.
- **Work/Edition/Item (item 1):** مدل سه‌سطحی `Work` (اثر فکری) -> `Book` (Edition/Manifestation؛ جدول `books` برای سازگاری نگه داشته شده) -> `BookItem` (نسخهٔ فیزیکی/Item) پیاده‌سازی شده؛ migrationهای H2/MySQL افزوده، backfill قطعی (یک Work به‌ازای هر Book/Edition بدون work_id، بدون حدس/fuzzy merge)، APIهای `/api/works` + aliasهای `/api/editions` و `/api/items`، لینک work در create/update/import کتاب، و DTOهای additive (`workId/workTitle`) برای Book/BookLoan/BookItem/PublicBook/MemberReservation.
- **Loan/Copy linkage (item 2):** لینک اختیاری امانت به `BookItem` (id/barcode) بدون حدس تخصیص تاریخی؛ loanهای قدیمی `book_item_id = NULL` می‌مانند؛ reconcile قطعی `BK-<bookId>-<n>`.

### هنوز کامل نشده (باید ادامه یابد)
- **Domain/Catalog تکمیلی (بعد از item 1):** موجودیت‌های Contributor/Subject hierarchy/Publisher/Series/Branch/Location، MARC/authority control، ادغام/حذف تکراری Work، و کامل‌سازی UI فرانت برای Work/Edition/Item.
- **Circulation کامل:** hold queue واقعی (صف/انتساب خودکار/hold shelf/انقضا/اعلان)، renewal policy مبتنی بر plan، overdue/fine policy کامل، رسید.
- **RBAC کامل:** permission enforcement سراسری، نقش سفارشی، scope شعبه/tenant، UI/قرارداد مدیریت.
- **Multi-tenant/Commercial:** ایزولاسیون tenant در همه جدول‌ها، branding/license/billing/plan limits واقعی.
- **University/Enterprise:** SSO (OIDC/SAML/LDAP/CAS)، SIS sync، course reserves، thesis repo، room booking، multi-branch transit.
- **Standards/Integrations:** MARC21/UNIMARC، Z39.50/SRU، OAI-PMH، SIP2، NCIP، webhooks/API keys.
- **Differentiators:** RFID، offline-first sync/conflict، self-checkout kiosk، acquisitions/serials، ILL، bots، migration wizards.
- **Operational proof:** deploy واقعی Render، smoke/integration روی staging، MySQL/SMTP واقعی، ماتریس کامل فرانت-بک‌اند، و بسته شواهد تست.

## رفع اشکال

| نشانه | بررسی |
| --- | --- |
| برنامه بالا نمی‌آید | پورت `8079`، پروفایل، متغیرهای محیطی و لاگ startup |
| خطای DB در production | `DB_URL/USERNAME/PASSWORD`، دسترسی شبکه، dialect |
| خطای Flyway/validate | migration ناموفق یا drift schema؛ migration اجراشده را دستکاری نکنید |
| 401 | token غایب/منقضی/نامعتبر یا authVersion قدیمی؛ دوباره login |
| 403 | نقش/مالکیت کافی نیست |
| ایمیل reset ارسال نمی‌شود | `PASSWORD_RESET_ENABLED`، `PUBLIC_APP_URL`، SMTP، لاگ و مشاهدهٔ side effect |
| اسکن گوشی نمی‌رسد | انقضای جلسه، QR/session/token، HTTPS، دسترسی شبکه، device token |
| جست‌وجوی metadata خالی | محدودیت providerهای بیرونی؛ ورود دستی |

## پشته فنی

Java 21، Spring Boot 4.1.1، Spring MVC، Spring Security، Spring Data JPA، WebSocket/STOMP، Bean Validation، Hibernate Envers، Flyway، H2، MySQL، springdoc-openapi و Maven Wrapper.


## Operations / Hardening notes

- Runtime: Spring Boot 4 / Java 21, Flyway migrations, H2 (test/dev) + MySQL profile/migrations.
- Production profile disables Swagger/OpenAPI by default and disables Flyway baseline-on-migrate.
- Correlation ID: every response includes `X-Request-Id` (also accepted from request header).
- Auth: JWT bearer token. Login has basic in-memory lockout/rate-limiting guard; production should use distributed rate limiting.
- Core rules enforced in service layer (code-side): member active check, max active loans/reservations, outstanding-fine block (configurable), reservation hold/queue, renewal policy by membership plan/settings, ISBN uniqueness check.
- See also: `docs/MIGRATIONS.md`, `docs/OPERATIONS_RUNBOOK.md`, `docs/API_AUTH_ERRORS.md`, `docs/CHECKLIST.md`.
