package com.pravah.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.Set;

// Login account of an employee (created when the employee activates).
// emp_id is UNIQUE: one login per employee. If two activation requests race,
// the database rejects the second insert.
@Entity
@Table(name = "pt_users")
@Data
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
}
