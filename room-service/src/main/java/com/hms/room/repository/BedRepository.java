package com.hms.room.repository;

import com.hms.room.entity.Bed;
import com.hms.room.entity.BedStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BedRepository extends JpaRepository<Bed, Long> {

    boolean existsByStudentId(Long studentId);

    long countByStatus(BedStatus status);

    @Query("SELECT b FROM Bed b JOIN FETCH b.room WHERE b.id = :bedId AND b.room.id = :roomId")
    Optional<Bed> findByIdAndRoomIdWithRoom(@Param("bedId") Long bedId, @Param("roomId") Long roomId);

    @Query("SELECT b FROM Bed b JOIN FETCH b.room WHERE b.studentId = :studentId")
    Optional<Bed> findByStudentIdWithRoom(@Param("studentId") Long studentId);
}
