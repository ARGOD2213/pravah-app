package com.pravah.backend.integration;

import com.jayway.jsonpath.JsonPath;
import com.pravah.backend.CapturingOtpSender;
import com.pravah.backend.TestcontainersConfiguration;
import com.pravah.backend.entity.Employee;
import com.pravah.backend.entity.User;
import com.pravah.backend.repository.EmployeeRepository;
import com.pravah.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of the HR flows against a real PostgreSQL (Testcontainers):
// onboard -> send OTP -> activate -> login (JWT) -> access by role.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HrFlowIntegrationTest {

    private static final String PASSWORD = "Secret@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CapturingOtpSender otpSender;

    // ---------------------------------------------------------------- helpers

    // Inserts a not-yet-activated employee with a unique email.
    private String newEmployee(String role) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Employee employee = new Employee();
        employee.setFirstName("Test");
        employee.setEmail("user-" + suffix + "@pravah.test");
        employee.setEmployeeCode("T" + suffix.toUpperCase());
        employee.setJoiningDate(LocalDate.now());
        employee.setAssignedRole(role);
        employeeRepository.save(employee);
        return employee.getEmail();
    }

    private String sendOtp(String email) throws Exception {
        mockMvc.perform(post("/api/activation/send-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
        return otpSender.lastOtpFor(email);
    }

    private int signup(String email, String otp) throws Exception {
        return mockMvc.perform(post("/api/activation/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.jwt");
    }

    private String activateAndLogin(String role) throws Exception {
        String email = newEmployee(role);
        assertEquals(200, signup(email, sendOtp(email)));
        return login(email);
    }

    private static String newEmployeeJson(String email, String code) {
        return newEmployeeJson(email, code, "EMPLOYEE");
    }

    private static String newEmployeeJson(String email, String code, String role) {
        return "{\"firstName\":\"Asha\",\"email\":\"" + email + "\",\"employeeCode\":\"" + code
                + "\",\"joiningDate\":\"2026-01-05\",\"role\":\"" + role + "\"}";
    }

    // ------------------------------------------------------------------ tests

    @Test
    void protectedEndpointWithoutTokenOrWithBadTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/employees/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/employees/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void employeeActivatesLogsInAndSeesOnlyOwnProfile() throws Exception {
        String email = newEmployee("ROLE_EMPLOYEE");
        assertEquals(200, signup(email, sendOtp(email)));
        String token = login(email);

        mockMvc.perform(get("/api/employees/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.role").value("ROLE_EMPLOYEE"));

        // Logged in, but wrong role -> 403 (not 401)
        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson("x@pravah.test", "X1")))
                .andExpect(status().isForbidden());
    }

    @Test
    void hrOnboardsEmployeeAndDuplicatesAreRejected() throws Exception {
        String hrToken = activateAndLogin("ROLE_HR");
        String code = "N" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String email = code.toLowerCase() + "@pravah.test";

        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson(email, code)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.role").value("ROLE_EMPLOYEE"));

        // same email (different case) -> 409
        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson(email.toUpperCase(), code + "B")))
                .andExpect(status().isConflict());
        // same employee code -> 409
        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson("other-" + email, code)))
                .andExpect(status().isConflict());
        // invalid body -> 400 with field errors
        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.firstName").exists());

        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk());

        // HR may not create an ADMIN (privilege escalation) -> 403
        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson("a-" + email, code + "A", "ADMIN")))
                .andExpect(status().isForbidden());

        // the new employee can now activate their own account
        assertEquals(200, signup(email, sendOtp(email)));
    }

    @Test
    void adminCanCreateAnotherAdmin() throws Exception {
        String adminToken = activateAndLogin("ROLE_ADMIN");
        String code = "A" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        mockMvc.perform(post("/api/employees").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newEmployeeJson(code.toLowerCase() + "@pravah.test", code, "ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
    }

    @Test
    void activationRules() throws Exception {
        // unknown email -> 404
        mockMvc.perform(post("/api/activation/send-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@pravah.test\"}"))
                .andExpect(status().isNotFound());

        String email = newEmployee("ROLE_EMPLOYEE");
        String firstOtp = sendOtp(email);
        String secondOtp = sendOtp(email);

        // only the newest OTP works
        if (!firstOtp.equals(secondOtp)) {
            assertEquals(400, signup(email, firstOtp));
        }
        assertEquals(200, signup(email, secondOtp));

        // second activation -> 409, and no new OTP for an active account -> 409
        assertEquals(409, signup(email, secondOtp));
        mockMvc.perform(post("/api/activation/send-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isConflict());

        // wrong password -> 401
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otpIsCancelledAfterFiveWrongAttempts() throws Exception {
        String email = newEmployee("ROLE_EMPLOYEE");
        String correctOtp = sendOtp(email);
        String wrongOtp = correctOtp.equals("000000") ? "111111" : "000000";

        for (int attempt = 1; attempt <= 5; attempt++) {
            assertEquals(400, signup(email, wrongOtp));
        }
        // the right code no longer works: the OTP was cancelled
        assertEquals(400, signup(email, correctOtp));

        // a fresh OTP works again
        assertEquals(200, signup(email, sendOtp(email)));
    }

    @Test
    void loginIsLockedAfterFiveWrongPasswords() throws Exception {
        String email = newEmployee("ROLE_EMPLOYEE");
        assertEquals(200, signup(email, sendOtp(email)));

        for (int attempt = 1; attempt <= 5; attempt++) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid Email or Password"));
        }

        // now even the correct password is refused
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(
                        "Account is locked after too many failed logins. Try again in 15 minutes."));

        // simulate the 15 minutes passing: the lock time is in the past -> login works again
        User user = userRepository.findByEmployeeEmail(email).orElseThrow();
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        userRepository.save(user);
        login(email);
    }

    @Test
    void sameOtpSubmittedConcurrentlyActivatesOnlyOnce() throws Exception {
        String email = newEmployee("ROLE_EMPLOYEE");
        String otp = sendOtp(email);

        int requestCount = 5;
        ExecutorService pool = Executors.newFixedThreadPool(requestCount);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < requestCount; i++) {
                tasks.add(() -> signup(email, otp));
            }

            int successes = 0;
            for (Future<Integer> result : pool.invokeAll(tasks)) {
                int httpStatus = result.get();
                if (httpStatus == 200) {
                    successes++;
                } else {
                    // the losers get 400 (OTP already used) or 409 (account exists), never 500
                    assertNotEquals(500, httpStatus);
                }
            }
            assertEquals(1, successes);
            assertEquals(true, userRepository.findByEmployeeEmail(email).isPresent());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void databaseRejectsDuplicateEmployeeEmail() {
        String email = newEmployee("ROLE_EMPLOYEE");

        Employee duplicate = new Employee();
        duplicate.setFirstName("Copy");
        duplicate.setEmail(email);
        duplicate.setEmployeeCode("DUP" + UUID.randomUUID().toString().substring(0, 6));
        assertThrows(DataIntegrityViolationException.class, () -> employeeRepository.saveAndFlush(duplicate));
    }
}
