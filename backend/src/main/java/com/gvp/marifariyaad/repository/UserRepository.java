package com.gvp.marifariyaad.repository;

import com.gvp.marifariyaad.entity.Role;
import com.gvp.marifariyaad.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findAllByOrderByCreatedAtDesc();
    List<User> findAllByRoleOrderByFullNameAsc(Role role);
}
