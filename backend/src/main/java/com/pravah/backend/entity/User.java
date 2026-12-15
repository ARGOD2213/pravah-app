package com.pravah.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.Set;

// Entities use @Getter/@Setter instead of Lombok @Data on purpose: @Data also
// generates equals/hashCode/toString over every field, including relations,
// which can trigger lazy loading, endless toString loops, or change a hashCode
// after the entity is saved and its id is set.
//
// Login account of an employee (created when the employee activates).
// emp_id is UNIQUE: one login per employee. If two activation requests race,
// the database rejects the second insert.
@Entity
@Table(name = "pt_users")
@Getter
@Setter
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @OneToOne
    @JoinColumn(name = "emp_id", nullable = false, unique = true)
    private Employee employee;

    @Column(name = "password_hash", nullable = false)
    private String password;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "pt_user_roles", joinColumns = @JoinColumn(name = "user_id"), inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles;

    // Brute-force protection for /api/auth/login (see LoginAttemptService).
    // "default 0" lets Hibernate add the column to an existing table safely.
    @Column(name = "failed_login_attempts", nullable = false, columnDefinition = "integer not null default 0")
    private int failedLoginAttempts = 0;

    // While this time is in the future, login is refused even with the right password.
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;
}
