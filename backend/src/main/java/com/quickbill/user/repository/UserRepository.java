package com.quickbill.user.repository;

import com.quickbill.user.entity.Role;

import com.quickbill.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);
    Optional<User> findByRole(Role role);
    Optional<User> findByIdAndIsActiveTrue(Long id);

    List<User> findByRoleAndIsActiveTrue(Role role);

    Page<User> findByIsActiveTrue(Pageable pageable);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByRole(Role role);

    long countByRoleAndIsActiveTrue(Role role);
}