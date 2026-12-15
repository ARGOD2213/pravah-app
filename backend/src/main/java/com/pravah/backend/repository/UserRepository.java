package com.pravah.backend.repository;

import com.pravah.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmployeeEmail(String email);

    // Wrong password: +1 in one SQL UPDATE (atomic), so parallel wrong
    // guesses are all counted - no read-modify-write race in Java.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.failedLoginAttempts = u.failedLoginAttempts + 1 where u.userId = :userId")
    int incrementFailedLoginAttempts(@Param("userId") Long userId);

    // Locks the account once the counter reaches the limit, and resets the counter.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.lockedUntil = :lockedUntil, u.failedLoginAttempts = 0 "
            + "where u.userId = :userId and u.failedLoginAttempts >= :maxAttempts")
    int lockIfTooManyFailures(@Param("userId") Long userId,
                              @Param("maxAttempts") int maxAttempts,
                              @Param("lockedUntil") LocalDateTime lockedUntil);

    // Successful login: forget earlier failures and any expired lock.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.failedLoginAttempts = 0, u.lockedUntil = null where u.userId = :userId")
    int resetLoginFailures(@Param("userId") Long userId);
}
