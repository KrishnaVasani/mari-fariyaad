package com.gvp.marifariyaad.repository;

import com.gvp.marifariyaad.entity.Complaint;
import com.gvp.marifariyaad.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    /*
     * NOTE: Complaint.user and Complaint.timeline are both LAZY and
     * spring.jpa.open-in-view=false, so anything that maps a Complaint to a DTO
     * must either run inside an open transaction or eagerly fetch what it needs.
     * These LEFT JOIN FETCH queries pull the user in with the complaint so the
     * DTO mapping does not fire one extra SELECT per row (N+1).
     */

    @Query("SELECT c FROM Complaint c LEFT JOIN FETCH c.user WHERE LOWER(c.ticketId) = LOWER(:ticketId)")
    Optional<Complaint> findByTicketIdIgnoreCase(@Param("ticketId") String ticketId);

    @Query("SELECT c FROM Complaint c LEFT JOIN FETCH c.user WHERE c.user = :user ORDER BY c.submittedAt DESC")
    List<Complaint> findAllByUserOrderBySubmittedAtDesc(@Param("user") User user);

    @Query("SELECT c FROM Complaint c LEFT JOIN FETCH c.user ORDER BY c.submittedAt DESC")
    List<Complaint> findAllByOrderBySubmittedAtDesc();

    boolean existsByTicketId(String ticketId);

    long countByUserId(Long userId);

    long countByStatus(com.gvp.marifariyaad.entity.ComplaintStatus status);
}
