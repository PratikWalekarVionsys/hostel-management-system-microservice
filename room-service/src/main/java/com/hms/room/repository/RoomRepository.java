package com.hms.room.repository;

import com.hms.room.entity.Room;
import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, Long> {

    boolean existsByHostelNameIgnoreCaseAndRoomNumberIgnoreCase(String hostelName, String roomNumber);

    @Query("SELECT r FROM Room r LEFT JOIN FETCH r.beds WHERE r.id = :id")
    Optional<Room> findByIdWithBeds(@Param("id") Long id);

    @Query("""
        SELECT r FROM Room r
        WHERE (:hostelName IS NULL OR LOWER(r.hostelName) = LOWER(:hostelName))
          AND (:roomType IS NULL OR r.roomType = :roomType)
          AND (:status IS NULL OR r.status = :status)
          AND (:hasAc IS NULL OR r.hasAc = :hasAc)
        """)
    Page<Room> searchRooms(
        @Param("hostelName") String hostelName,
        @Param("roomType") RoomType roomType,
        @Param("status") RoomStatus status,
        @Param("hasAc") Boolean hasAc,
        Pageable pageable
    );
    @Query("SELECT r.roomType, COUNT(r) FROM Room r GROUP BY r.roomType")
    List<Object[]> countByRoomType();
}
