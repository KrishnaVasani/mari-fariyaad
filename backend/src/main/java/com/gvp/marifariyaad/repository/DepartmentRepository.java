package com.gvp.marifariyaad.repository;

import com.gvp.marifariyaad.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.adminUser WHERE d.active = true ORDER BY d.displayOrder ASC")
    List<Department> findAllByActiveTrueOrderByDisplayOrderAsc();

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.adminUser ORDER BY d.displayOrder ASC")
    List<Department> findAllByOrderByDisplayOrderAsc();

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.adminUser WHERE UPPER(d.code) = UPPER(:code)")
    Optional<Department> findByCode(@Param("code") String code);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCode(String code);

    long countByActiveTrue();

    long countByAdminUserId(Long adminUserId);
}
