# Pravah HRMS - interview notes

Short answers taken from the code. Names match the repository.

**Q: Explain the main flow.**
HR calls `POST /api/employees` (employee saved inactive) -> employee calls
`POST /api/activation/send-otp` (OTP stored, 10 min) -> `POST /api/activation/signup` (OTP checked,
`pt_users` row with BCrypt hash, employee active) -> `POST /api/auth/login` (JWT) ->
`GET /api/employees/me` with `Authorization: Bearer <jwt>`.

**Q: How does JWT authentication work here?**
`AuthController.login()` lets `AuthenticationManager` check the BCrypt hash, then `JwtUtils.generateToken()`
signs a token (HS256, subject = email, claim `role`, 24 h). On each request `JwtFilter` verifies the
token, loads the user with `CustomUserDetailsService` and puts it in the `SecurityContext`.
`SecurityConfig` then decides access.

**Q: 401 vs 403?**
401 = not authenticated (no token, bad signature, expired) - from the `HttpStatusEntryPoint` in
`SecurityConfig`. 403 = authenticated but not allowed (an employee calling `GET /api/employees`).
Both are checked in `HrFlowIntegrationTest`.

**Q: Why load roles from the database on every request instead of trusting the token?**
So a removed role or deleted user takes effect at once, even if an old token is still valid. Cost:
one indexed query per request.

**Q: Where is the JWT secret?**
`app.jwt.secret` from the `JWT_SECRET` environment variable. `JwtUtils` fails at startup if it is
shorter than 32 bytes. Earlier it was hard-coded in the class; the database password was also in
`application.properties` and now comes from `DB_PASSWORD`.

**Q: How do you prevent duplicate employees?**
`EmployeeService.createEmployee()` checks `existsByEmail` / `existsByEmployeeCode` (clear 409 message),
and `pt_employee.email` / `employee_code` are UNIQUE in the database. If two HR users race past the
check, the second insert fails with `DataIntegrityViolationException` -> 409 in
`GlobalExceptionHandler.handleConstraintViolation`.

**Q: What if the same OTP is submitted twice at the same time?**
`EmployeeOtpRepository.findUsableOtpForUpdate()` uses `@Lock(PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`).
The second request waits for the first transaction; then PostgreSQL re-checks the row, sees
`is_used = true` and returns nothing -> 400. Backup: `pt_users.emp_id` is UNIQUE -> 409.
`sameOtpSubmittedConcurrentlyActivatesOnlyOnce` sends 5 parallel requests and expects exactly one success.

**Q: Why pessimistic locking for the OTP and not optimistic?**
An OTP is a one-time token with a tiny transaction. Waiting briefly and then failing cleanly is
simpler than catching version conflicts and retrying. Optimistic locking suits rarely-conflicting
edits of normal records.

**Q: What does `@Transactional` protect in signup?**
Marking the OTP used, inserting the user and activating the employee happen together. If the user
insert fails, the OTP is not left "used" and the employee stays inactive.

**Q: Is signup idempotent?**
A repeat after success returns 409 ("User already exists!") and creates nothing. The account-exists
check runs before the OTP is consumed.

**Q: How is the OTP generated and protected?**
`SecureRandom`, 6 digits, 10-minute expiry, single use, older unused OTPs cancelled when a new one is
sent, and cancelled after 5 wrong guesses (`ActivationService.MAX_FAILED_ATTEMPTS`). Missing: a rate
limit on requesting new OTPs and on login (e.g. Bucket4j per IP/email).

**Q: A wrong OTP throws an exception - doesn't that roll back the failed-attempt counter?**
It would by default. `verifyAndSignup` is annotated `@Transactional(noRollbackFor = InvalidOtpException.class)`,
so the counter update commits even though the request ends with 400. The counter itself is increased with
one SQL `UPDATE ... set failed_attempts = failed_attempts + 1` (`EmployeeOtpRepository.incrementFailedAttempts`),
an atomic operation, so parallel wrong guesses are not lost. Test: `otpIsCancelledAfterFiveWrongAttempts`.

**Q: How do you stop password guessing on login?**
`LoginAttemptService`: each wrong password adds 1 to `pt_users.failed_login_attempts` with one atomic
SQL `UPDATE`; at 5 the account gets `locked_until = now + 15 min`. `CustomUserDetailsService` builds the
user with `accountLocked(true)` while locked, so Spring Security throws `LockedException` before even
checking the password. A successful login resets the counter. Trade-off: someone can lock a user out on
purpose, so the lock is short. Test: `loginIsLockedAfterFiveWrongPasswords`.

**Q: How are passwords stored?**
Only the BCrypt hash (`BCryptPasswordEncoder`) in `pt_users.password_hash`. Login errors use the same
message for wrong email and wrong password.

**Q: Why is CSRF disabled?**
CSRF attacks rely on the browser sending cookies automatically. This API uses a token in the
`Authorization` header and no cookies, so there is nothing for CSRF to abuse.

**Q: How are errors returned?**
`GlobalExceptionHandler` extends `ResponseEntityExceptionHandler` and returns ProblemDetail JSON
(`status`, `title`, `detail`, plus `errors` for validation). The frontend shows `detail` via
`getErrorMessage()` in `services/api.js`.

**Q: What happens if the database is down?**
Requests that need the DB fail with 500, `/actuator/health` reports `DOWN`. No retry or cache.

**Q: How would it scale?**
The backend is stateless (JWT, no session), so more instances can run behind a load balancer.
The database is the shared state; add paging on `GET /api/employees` as data grows
(`pt_employee_otp.emp_id` already has an index because PostgreSQL does not index foreign keys by itself).

**Q: How is it tested?**
Mockito unit tests for `ActivationService`, `EmployeeService`, `JwtUtils`; `HrFlowIntegrationTest`
runs the real app against PostgreSQL from Testcontainers, with `CapturingOtpSender` replacing the
console sender so the test can read the OTP. CI runs backend tests and frontend lint + build.

**Q: Can an HR user make someone an admin?**
No. `EmployeeController.createEmployee()` passes `callerIsAdmin` to `EmployeeService.createEmployee()`;
requesting role ADMIN without being ADMIN throws `AccessDeniedException` -> 403. URL rules alone
(`hasAnyRole("HR","ADMIN")`) could not express this, because it depends on the request body.

**Q: What is missing?**
Attendance/leave/payroll, IP-based rate limiting, token revocation, an email/SMS OTP sender,
and employee update/deactivate endpoints.
