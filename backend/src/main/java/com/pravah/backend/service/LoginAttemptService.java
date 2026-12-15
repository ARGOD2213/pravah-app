package com.pravah.backend.service;

import com.pravah.backend.entity.User;
import com.pravah.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

// Locks an account for LOCK_MINUTES after MAX_FAILED_LOGINS wrong passwords in a row.
// The lock itself is enforced by CustomUserDetailsService (accountLocked flag),
// which makes Spring Security refuse the login before it even checks the password.
//
// Each method is its own transaction, so a failure is counted (committed)
// even though the login request itself ends with 401.
@Service
public class LoginAttemptService {

    public static final int MAX_FAILED_LOGINS = 5;
    public static final int LOCK_MINUTES = 15;

    private final UserRepository userRepository;

    public LoginAttemptService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public void recordFailedLogin(String email) {
        Optional<User> user = userRepository.findByEmployeeEmail(normalize(email));
        if (user.isEmpty()) {
            return; // unknown email: nothing to count
        }
        Long userId = user.get().getUserId();
        userRepository.incrementFailedLoginAttempts(userId);
        userRepository.lockIfTooManyFailures(userId, MAX_FAILED_LOGINS, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
    }

    @Transactional
    public void recordSuccessfulLogin(String email) {
        Optional<User> user = userRepository.findByEmployeeEmail(normalize(email));
        if (user.isPresent() && (user.get().getFailedLoginAttempts() > 0 || user.get().getLockedUntil() != null)) {
            userRepository.resetLoginFailures(user.get().getUserId());
        }
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
