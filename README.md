# Pravah HRMS

Pravah is a small HR Management System. HR (or an admin) adds employees to the employee master;
each employee then activates their own login with a one-time password (OTP), sets a password, and
logs in to get a JWT. With that token they can see their own profile; HR and ADMIN users can also
list and onboard employees. Backend is Spring Boot + PostgreSQL, frontend is React (Vite).

| Area | Technology |
|------|------------|
| Backend | Java 17, Spring Boot 4.0 (Web MVC, Data JPA, Security, Validation, Actuator) |
| Auth | JWT (jjwt 0.11.5, HS256), BCrypt password hashes, stateless sessions |
| Database | PostgreSQL (Neon in the cloud, Docker locally); tables created by Hibernate `ddl-auto=update` |
| Frontend | React 19, React Router 7, Axios, Vite 7 |
| Tests | JUnit 5, Mockito, Spring MockMvc, Testcontainers (real PostgreSQL in Docker) |
| CI | GitHub Actions `.github/workflows/ci.yml`: backend `./mvnw -B verify`, frontend `npm run lint` + `npm run build` |
| Deploy | Backend `backend/Dockerfile` (Render), frontend `frontend/vercel.json` (Vercel) |

> `Pravah_KT.docx`, `Pravah_KT.zip` and `temp_kt_extract/` are earlier KT material kept as they are.

---

## 1. Architecture

```mermaid
flowchart LR
    Browser[React app<br/>Login / Activate / Dashboard] -->|HTTPS JSON<br/>Authorization: Bearer JWT| JF[JwtFilter]
    JF --> SC[SecurityConfig rules<br/>public / authenticated / HR+ADMIN]
    SC --> AC[AuthController]
    SC --> ACT[ActivationController]
    SC --> EC[EmployeeController]
    AC --> AM[AuthenticationManager<br/>+ CustomUserDetailsService]
    AC --> JU[JwtUtils]
    ACT --> AS[ActivationService]
    EC --> ES[EmployeeService]
    AS --> OS[OtpSender<br/>ConsoleOtpSender]
    AS --> REPO[Spring Data repositories]
    ES --> REPO
    AM --> REPO
    REPO --> DB[(PostgreSQL<br/>pt_employee, pt_users,<br/>pt_role_master, pt_user_roles,<br/>pt_employee_otp)]
    AC -. exceptions .-> GEH[GlobalExceptionHandler<br/>ProblemDetail 400/401/404/409]
    ACT -. exceptions .-> GEH
    EC -. exceptions .-> GEH
```

- **React frontend** (`frontend/src`) - three pages; the dashboard shows the user's profile and, for
  HR/ADMIN, the `EmployeeAdmin` panel (hiding it is only convenience - the backend checks roles again). `services/api.js` is one Axios instance that
  adds `Authorization: Bearer <token>` from `localStorage` to every call; `getErrorMessage()` shows
  the `detail` text of a backend error.
- **JwtFilter** (`security/JwtFilter.java`) - runs before every request. If there is a valid Bearer
  token, it loads the user from the database and marks the request as logged in.
- **SecurityConfig** (`security/SecurityConfig.java`) - which URL needs what: public, any logged-in
  user, or `ROLE_HR`/`ROLE_ADMIN`. Missing/bad token -> 401, wrong role -> 403. Also CORS and the BCrypt encoder.
- **Controllers** - only HTTP work (read body, call service, return status).
- **Services** - business rules and transactions: `ActivationService` (OTP + account creation),
  `EmployeeService` (onboarding + profile), `CustomUserDetailsService` (load user for Spring Security).
- **Repositories** - Spring Data JPA interfaces; SQL is generated from method names or written as JPQL `@Query`.
- **GlobalExceptionHandler** (`exception/GlobalExceptionHandler.java`) - one place that turns
  exceptions into ProblemDetail JSON errors.
- **DataSeeder** (`config/DataSeeder.java`) - at startup inserts the 3 roles, a first ADMIN employee
  and a sample employee (none activated, no passwords).

---

## 2. Project structure

```
backend/src/main/java/com/pravah/backend
├── BackendApplication.java            main class
├── config/DataSeeder.java             roles + first admin + sample employee at startup
├── controller
│   ├── AuthController.java            POST /api/auth/login
│   ├── ActivationController.java      POST /api/activation/send-otp, /signup
│   └── EmployeeController.java        GET /api/employees/me, GET/POST /api/employees
├── dto
│   ├── AuthRequest / AuthResponse     login body / login result (jwt + message)
│   ├── EmailRequest / SignupRequest   activation bodies (validated)
│   ├── CreateEmployeeRequest          onboarding body (validated)
│   └── EmployeeResponse               employee JSON returned by the API
├── entity
│   ├── Employee.java                  table pt_employee (HR master)
│   ├── User.java                      table pt_users (login account) + pt_user_roles
│   ├── Role.java                      table pt_role_master
│   └── EmployeeOtp.java               table pt_employee_otp
├── exception
│   ├── GlobalExceptionHandler.java    exception -> ProblemDetail
│   ├── EmployeeNotFoundException      -> 404
│   ├── AlreadyExistsException         -> 409
│   └── InvalidOtpException            -> 400
├── repository                          EmployeeRepository, UserRepository, RoleRepository, EmployeeOtpRepository
├── security
│   ├── SecurityConfig.java            URL rules, 401/403, CORS, BCrypt, AuthenticationManager
│   ├── JwtFilter.java                 reads and checks the Bearer token on each request
│   └── JwtUtils.java                  creates / parses JWTs (secret from config)
└── service
    ├── ActivationService.java         send OTP, verify OTP + create account
    ├── EmployeeService.java           onboard employee, list, own profile
    ├── CustomUserDetailsService.java  loads user + roles + locked flag for Spring Security
    ├── LoginAttemptService.java       counts wrong passwords, locks the login for 15 minutes after 5
    ├── OtpSender.java                 interface for sending OTPs
    └── ConsoleOtpSender.java          dev implementation: writes OTP to the log
backend/src/main/resources/application.properties   all settings, secrets via environment variables
backend/src/test/java/com/pravah/backend
├── TestcontainersConfiguration.java   postgres:16-alpine + CapturingOtpSender for tests
├── CapturingOtpSender.java            test OtpSender that remembers the last OTP
├── BackendApplicationTests.java       context starts with a real DB
├── service/ActivationServiceTest.java unit tests (Mockito)
├── service/EmployeeServiceTest.java   unit tests (Mockito)
├── security/JwtUtilsTest.java         token create / forged / expired / short secret
└── integration/HrFlowIntegrationTest.java  full flows + 401/403 + race test on PostgreSQL
frontend/src
├── App.jsx                            routes: /login, /activate, /dashboard (protected)
├── pages/Login.jsx, Activate.jsx, Dashboard.jsx   Dashboard calls GET /api/employees/me
├── components/EmployeeAdmin.jsx       HR/ADMIN only: list employees + "Add employee" form (POST /api/employees)
└── services/api.js, auth.service.js   Axios instance + auth calls
```

---

## 3. Database

| Table | Key columns | Constraints / indexes | Why |
|-------|-------------|-----------------------|-----|
| `pt_employee` | `emp_id` PK, `email`, `employee_code`, `is_active`, `assigned_role`, names, designation, department, joining_date | `email` **UNIQUE NOT NULL**, `employee_code` **UNIQUE** | Duplicate protection for the HR master: one row per email and per code, even if two HR users submit at the same time. `assigned_role` = role the login gets on activation (null on old rows = `ROLE_EMPLOYEE`). |
| `pt_users` | `user_id` PK, `emp_id` FK, `password_hash`, `failed_login_attempts`, `locked_until` | `emp_id` **UNIQUE NOT NULL** | One login account per employee. This constraint is the last guard against a double activation. Only the BCrypt hash is stored. The last two columns lock the login after 5 wrong passwords. |
| `pt_role_master` | `role_id` PK, `role_name` | `role_name` **UNIQUE** | `ROLE_ADMIN`, `ROLE_HR`, `ROLE_EMPLOYEE`. |
| `pt_user_roles` | `user_id`, `role_id` | join table (many-to-many) | Roles of a user. Loaded eagerly with the user. |
| `pt_employee_otp` | `otp_id` PK, `emp_id` FK, `otp_code`, `expiry_time`, `is_used`, `failed_attempts` | index `idx_employee_otp_emp_id` on `emp_id` | One row per OTP sent; usable once, for 10 minutes, cancelled after 5 wrong guesses. |

PostgreSQL creates an index for every primary key and unique constraint, so lookups by employee
email, employee code and `pt_users.emp_id` are index lookups. Foreign key columns are **not**
indexed automatically, so `pt_employee_otp.emp_id` has its own index (`idx_employee_otp_emp_id`),
because every OTP query filters by employee. Constraint names
are generated by Hibernate (e.g. `ukaf1m...`), because the entities do not name them.

---

## 4. API walkthrough

Base URL locally: `http://localhost:8080`. Error responses are ProblemDetail JSON:

```json
{ "type": "about:blank", "title": "Conflict", "status": 409,
  "detail": "An employee with email asha@pravah.com already exists", "instance": "/api/employees" }
```
Validation errors add `"errors": { "field": "message" }`.

### 4.1 POST /api/activation/send-otp - send an activation OTP
**Who:** public (no token). **Body:** `{ "email": "pavan@example.com" }`
**Response:** `200` `"OTP Sent Successfully (Check Console/Email)"`; `404` unknown email; `409` already activated; `400` invalid email.

**Flow:** `ActivationController.sendOtp()` -> `ActivationService.sendMfaOtp()` ->
`EmployeeRepository.findByEmail()` -> `EmployeeOtpRepository.findUnusedOtps()` / `save()` -> `OtpSender.sendOtp()`
1. `@Valid` checks the email format.
2. Email is trimmed and lower-cased, employee loaded (404 if missing).
3. Already active -> `AlreadyExistsException` -> 409 (no OTP is sent to an active account).
4. All older unused OTPs of this employee are marked used, so only the newest one works.
5. A 6-digit OTP from `SecureRandom` is saved with expiry now + 10 minutes.
6. `ConsoleOtpSender` writes it to the backend log (dev stand-in for email/SMS).

**Interview angles**
- *Duplicate requests:* calling it twice just replaces the OTP (old ones cancelled); no account is created by this endpoint.
- *Transaction:* `@Transactional` - cancelling old OTPs and saving the new one commit together.
- *Security:* `SecureRandom` so OTPs are not predictable. There is **no rate limit**, and the 404 tells
  whether an email exists (account enumeration) - see Known limits.
- *Failure:* if the OTP sender threw an exception, the transaction would roll back and the OTP row would not be kept.

### 4.2 POST /api/activation/signup - verify OTP and create the login
**Who:** public. **Body:** `{ "email": "pavan@example.com", "otp": "123456", "password": "Secret@123" }`
**Response:** `200` `"Account Activated Successfully. You can now login."`; `400` wrong/expired/used OTP or invalid body; `404` unknown email; `409` account already exists.

**Flow:** `ActivationController.signup()` -> `ActivationService.verifyAndSignup()` ->
`UserRepository.findByEmployeeEmail()` -> `EmployeeOtpRepository.findUsableOtpForUpdate()` ->
`RoleRepository.findByRoleName()` -> `UserRepository.saveAndFlush()` -> employee `is_active = true`
1. `@Valid`: OTP must be 6 digits, password 8-72 characters.
2. If a login already exists -> 409 **before** touching the OTP, so it is not wasted.
3. `findUsableOtpForUpdate` selects the OTP only if the code matches, it is not used and not expired - with
   `SELECT ... FOR UPDATE` (pessimistic lock). None -> `recordFailedAttempt()` adds 1 to `failed_attempts`
   of the open OTP (`incrementFailedAttempts`), cancels it after 5 wrong tries
   (`cancelOtpsWithTooManyFailures`), then `InvalidOtpException` -> 400.
4. OTP marked used; user created with a BCrypt hash and the employee's `assigned_role`.
5. `saveAndFlush` inserts the user immediately; employee set active; commit.

**Interview angles**
- *Concurrency (same OTP sent twice at once):* the first request locks the OTP row; the second waits.
  After the first commits, PostgreSQL re-checks the row for the waiting `FOR UPDATE`, sees
  `is_used = true`, returns nothing -> 400. Backup guard: `pt_users.emp_id` is UNIQUE, so even without
  the lock a second account insert fails -> `DataIntegrityViolationException` -> 409.
  Proven by `HrFlowIntegrationTest.sameOtpSubmittedConcurrentlyActivatesOnlyOnce` (5 parallel requests, exactly one 200, no 500).
- *Transaction:* the whole method is `@Transactional`. If creating the user fails, marking the OTP used
  and activating the employee are rolled back too (the earlier version saved the OTP as used first, outside any transaction).
- *Why pessimistic here:* it is a one-time token; we want the second request to wait and then fail
  cleanly, not both succeed. The lock is short (one row, one small transaction).
- *Idempotency:* repeating a successful signup returns 409, never a second account.
- *Brute force:* after `MAX_FAILED_ATTEMPTS` (5) wrong codes the OTP is cancelled and a new one must be
  requested. The counter is increased with one SQL `UPDATE ... set failed_attempts = failed_attempts + 1`
  (atomic in the database, so parallel wrong guesses are all counted).
- *Transaction trick:* the method is `@Transactional(noRollbackFor = InvalidOtpException.class)`. A wrong OTP
  throws an exception, which would normally roll back the counter increase; `noRollbackFor` keeps it.
  Proven by `HrFlowIntegrationTest.otpIsCancelledAfterFiveWrongAttempts`.
- *Security:* password stored only as a BCrypt hash.

### 4.3 POST /api/auth/login - get a JWT
**Who:** public. **Body:** `{ "email": "pavan@example.com", "password": "Secret@123" }`
**Response:** `200` `{ "jwt": "eyJhbGciOi...", "message": "Login Successful" }`; `401` `"Invalid Email or Password"`; `401` "Account is locked after too many failed logins..." while locked; `400` blank fields.

**Flow:** `AuthController.login()` -> `AuthenticationManager.authenticate()` ->
`CustomUserDetailsService.loadUserByUsername()` -> `UserRepository.findByEmployeeEmail()` -> BCrypt compare ->
`LoginAttemptService.recordFailedLogin()` / `recordSuccessfulLogin()` -> `JwtUtils.generateToken()`
1. Email lower-cased; Spring Security loads the user. If `locked_until` is in the future the user is
   built with `accountLocked(true)` and Spring throws `LockedException` before checking the password
   -> `GlobalExceptionHandler.handleLockedAccount` -> 401.
2. Wrong email or password -> `BadCredentialsException`. `AuthController` calls
   `LoginAttemptService.recordFailedLogin()` (counter +1 with an atomic SQL `UPDATE`, lock for 15 minutes
   at 5 failures) and re-throws -> `handleBadLogin` -> 401, same message for both cases.
3. Success -> `recordSuccessfulLogin()` resets the counter; a JWT is signed (HS256) with subject = email,
   claim `role`, expiry `app.jwt.expiration-ms` (24 h).

**Interview angles**
- *Stateless:* no server session; every request carries the token, so any backend instance can serve it.
- *Secret:* `app.jwt.secret` comes from `JWT_SECRET`; `JwtUtils` refuses to start with a key shorter than 32 bytes.
- *No logout/revocation list:* a token stays valid until it expires, but roles are re-read from the DB on every request (see 4.4).
- *Brute force:* 5 wrong passwords in a row lock the account for 15 minutes (`LoginAttemptService.MAX_FAILED_LOGINS`,
  `LOCK_MINUTES`). `recordFailedLogin` is its own `@Transactional` method called from the (non-transactional)
  controller, so the count is committed even though the request ends in 401.
  Proven by `HrFlowIntegrationTest.loginIsLockedAfterFiveWrongPasswords`.
- *Trade-off:* an attacker can lock someone out on purpose by sending 5 wrong passwords (denial of service);
  the lock is short for that reason. The "locked" message also tells that the account exists.

### 4.4 GET /api/employees/me - my profile
**Who:** any logged-in user. **Header:** `Authorization: Bearer <jwt>`
**Response:** `200`
```json
{ "empId": 2, "employeeCode": "EMP001", "firstName": "Pavan", "lastName": "User",
  "email": "pavan@example.com", "mobileNumber": null, "designation": "Developer",
  "department": null, "joiningDate": "2026-12-15", "active": true, "role": "ROLE_EMPLOYEE" }
```
`401` without a token or with a bad/expired token.

**Flow:** `JwtFilter.doFilterInternal()` -> `JwtUtils.extractUsername()` -> `CustomUserDetailsService.loadUserByUsername()`
-> `EmployeeController.getMyProfile()` -> `EmployeeService.getEmployeeByEmail()` -> `EmployeeRepository.findByEmail()`
1. `JwtFilter` verifies signature and expiry; invalid -> request stays anonymous -> the `HttpStatusEntryPoint` in `SecurityConfig` returns 401.
2. User and roles are loaded from the DB and put in the `SecurityContext`.
3. The controller gets `Authentication`; `authentication.getName()` is the email from the verified token.

**Interview angles**
- *Ownership:* the email comes from the token, never from the URL or body, so a user can only read their own profile (no IDOR).
- *401 vs 403:* no/bad token = 401 (who are you?); valid token but wrong role = 403 (you may not). Both tested in `HrFlowIntegrationTest`.
- *Roles fresh from DB:* the `role` claim in the token is only for the frontend; access decisions use roles loaded on each request, so removing a role takes effect immediately.

### 4.5 GET /api/employees - list employees
**Who:** `ROLE_HR` or `ROLE_ADMIN` (403 for others, 401 without token).
**Response:** `200` array of `EmployeeResponse`.
**Flow:** `EmployeeController.getAllEmployees()` -> `EmployeeService.getAllEmployees()` -> `EmployeeRepository.findAll()`.
*Angles:* read-only transaction; the role rule lives in one place (`SecurityConfig`); no paging (Known limits).

### 4.6 POST /api/employees - onboard an employee
**Who:** `ROLE_HR` or `ROLE_ADMIN`.
**Body:**
```json
{ "firstName": "Asha", "lastName": "Rao", "email": "asha@pravah.com", "mobileNumber": "9000000001",
  "designation": "Analyst", "department": "Finance", "joiningDate": "2026-01-05",
  "employeeCode": "EMP010", "role": "EMPLOYEE" }
```
**Response:** `201` `EmployeeResponse` with `"active": false`; `400` validation errors; `409` duplicate email or code; `403` wrong role, or an HR user trying to create an ADMIN.

**Flow:** `EmployeeController.createEmployee()` (works out `callerIsAdmin` from the caller's authorities) ->
`EmployeeService.createEmployee(request, callerIsAdmin)` ->
`EmployeeRepository.existsByEmail()`, `existsByEmployeeCode()`, `saveAndFlush()` -> `pt_employee`
1. `@Valid` on `CreateEmployeeRequest` (first name, email, code, joining date required; role EMPLOYEE/HR/ADMIN).
2. Email lower-cased, code upper-cased, role turned into `ROLE_...`.
3. Role ADMIN requested by a non-admin -> `AccessDeniedException` -> 403.
4. Duplicate email/code -> `AlreadyExistsException` -> 409.
5. Saved as inactive; the employee then uses 4.1 + 4.2 to activate.

**Interview angles**
- *Duplicate protection:* friendly `exists...` checks plus the UNIQUE constraints on `email` and
  `employee_code`. Two HR users creating the same employee at the same moment: one insert wins, the
  other hits the constraint -> 409 (`handleConstraintViolation`). `databaseRejectsDuplicateEmployeeEmail` proves the constraint exists.
- *Idempotency:* a retried POST returns 409, not a second employee.
- *Privilege escalation:* HR may onboard EMPLOYEE and HR users but not ADMIN; only an ADMIN can create
  another ADMIN. Tested in `hrOnboardsEmployeeAndDuplicatesAreRejected` (403) and `adminCanCreateAnotherAdmin` (201).

### 4.7 GET /actuator/health
**Who:** public. `{"status":"UP"}`, or `DOWN` if the database is unreachable.

---

## 5. Cross-cutting

- **Security flow:** `JwtFilter` -> `SecurityConfig` rules -> controller. CSRF is disabled because the
  API uses a header token and no cookies. Sessions are `STATELESS`. Passwords use `BCryptPasswordEncoder`.
- **CORS:** `SecurityConfig.corsConfigurationSource()` allows the origins in `app.cors.allowed-origins`
  (`CORS_ALLOWED_ORIGINS`, default `*`). Set it to the real frontend URL in production.
- **Error handling:** `GlobalExceptionHandler` (extends `ResponseEntityExceptionHandler`):

  | Exception | Status |
  |-----------|--------|
  | `MethodArgumentNotValidException` | 400 + `errors` map |
  | `InvalidOtpException` | 400 |
  | `LockedException` (too many wrong passwords) | 401, "Account is locked ..." |
  | `AuthenticationException` (bad login) | 401 |
  | `EmployeeNotFoundException` | 404 |
  | `AlreadyExistsException`, `DataIntegrityViolationException` | 409 |
  | no/bad token (security entry point) | 401 (empty body) |
  | wrong role (access denied), `AccessDeniedException` (HR creating ADMIN) | 403 |

- **Transactions:** `@Transactional` on `ActivationService.sendMfaOtp`, `verifyAndSignup` (keeps the failed-attempt counter on a wrong OTP via `noRollbackFor`) and `EmployeeService.createEmployee`; reads are `readOnly`.
- **Caching, IP rate limiting:** not implemented (per-account lockouts exist, see 4.2 and 4.3).
- **Logging:** SLF4J. OTPs are logged by `ConsoleOtpSender` (dev only); rejected JWTs at DEBUG; constraint violations at WARN.
- **Config / secrets** (`application.properties`): `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`,
  `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS`, `ADMIN_EMAIL`, `PORT`. The defaults only work for a local
  Docker database; no real password or production secret is committed.

---

## 6. How to run

**Backend**
```bash
docker run -d --name pravah-db -p 5432:5432 -e POSTGRES_PASSWORD=postgres postgres:16
cd backend
./mvnw spring-boot:run          # http://localhost:8080
# against Neon / another DB:
# DB_URL=jdbc:postgresql://<host>/neondb?sslmode=require DB_USERNAME=... DB_PASSWORD=... JWT_SECRET=... ./mvnw spring-boot:run
```
First admin: `DataSeeder` creates employee `admin@pravah.local` (or `ADMIN_EMAIL`) with role ADMIN.
Open the frontend, choose "Activate Account", enter that email, copy the OTP from the backend log,
set a password, then log in.

**Frontend**
```bash
cd frontend
npm install
npm run dev                     # http://localhost:5173, API URL from frontend/.env (VITE_API_URL)
```

## 7. How to test

```bash
cd backend && ./mvnw -B verify          # needs Docker (Testcontainers starts postgres:16-alpine)
cd frontend && npm run lint && npm run build
```

| Test | What it proves |
|------|----------------|
| `ActivationServiceTest` | unknown email rejected, active account gets no OTP, OTP is 6 digits / 10 min / old ones cancelled, wrong OTP rejected and counted, existing account rejected without using the OTP, user gets hashed password + assigned role, default role |
| `EmployeeServiceTest` | email/code/role normalisation, new employee inactive, duplicate email and code rejected, only ADMIN can create ADMIN, unknown profile -> not found |
| `JwtUtilsTest` | token carries email + role, token signed with another key rejected, expired token rejected, short secret fails at startup |
| `HrFlowIntegrationTest.protectedEndpointWithoutTokenOrWithBadTokenReturns401` | 401 without token and with a garbage token |
| `HrFlowIntegrationTest.employeeActivatesLogsInAndSeesOnlyOwnProfile` | full activate -> login -> `/me`; 403 for an employee on HR endpoints |
| `HrFlowIntegrationTest.hrOnboardsEmployeeAndDuplicatesAreRejected` | HR creates employee (201), duplicate email/code 409, validation 400, HR cannot create ADMIN (403), new employee can activate |
| `HrFlowIntegrationTest.adminCanCreateAnotherAdmin` | ADMIN may create an ADMIN employee |
| `HrFlowIntegrationTest.activationRules` | 404 unknown email, only newest OTP works, second signup 409, no OTP for active account, wrong password 401 |
| `HrFlowIntegrationTest.otpIsCancelledAfterFiveWrongAttempts` | 5 wrong codes cancel the OTP (counter survives the exception), a new OTP works |
| `HrFlowIntegrationTest.loginIsLockedAfterFiveWrongPasswords` | 5 wrong passwords lock the login (even the right password gets 401), login works again after the lock time |
| `HrFlowIntegrationTest.sameOtpSubmittedConcurrentlyActivatesOnlyOnce` | race condition: 5 parallel signups with one OTP -> exactly one account |
| `HrFlowIntegrationTest.databaseRejectsDuplicateEmployeeEmail` | UNIQUE constraint on `pt_employee.email` exists |
| `HrFlowIntegrationTest.healthIsPublic` | health check needs no token |
| `BackendApplicationTests` | the app starts against a real PostgreSQL |

## 8. Not implemented / known limits

- No attendance, leave or payroll modules yet - only employee master, activation and login.
- No IP-based rate limiting. Per account there is protection (OTP cancelled after 5 wrong guesses, login locked
  15 minutes after 5 wrong passwords), but new OTPs can be requested at any time and one IP can try many accounts.
- `send-otp` returns 404 for unknown emails, which reveals whether an employee email exists.
- OTPs are only written to the log (`ConsoleOtpSender`); no email/SMS provider is wired in.
- JWTs cannot be revoked before expiry (no refresh tokens, no deny-list); the frontend keeps the token in `localStorage`.
- No update/deactivate employee endpoints, no paging on the employee list.
- Schema is managed by Hibernate `ddl-auto=update`, not migrations; unique constraint names are auto-generated.
- Default CORS setting is `*` - set `CORS_ALLOWED_ORIGINS` for production.

See `docs/INTERVIEW-NOTES.md` for short Q&A.
