package com.hms.room.service;

import com.hms.room.dto.BedResponse;
import com.hms.room.dto.CreateRoomRequest;
import com.hms.room.dto.MyBedResponse;
import com.hms.room.dto.RoomAllocatedEvent;
import com.hms.room.dto.RoomDetailResponse;
import com.hms.room.dto.RoomSummaryResponse;
import com.hms.room.dto.UpdateBedStatusRequest;
import com.hms.room.dto.UpdateRoomRequest;
import com.hms.room.entity.Bed;
import com.hms.room.entity.BedStatus;
import com.hms.room.entity.Room;
import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import com.hms.room.repository.BedRepository;
import com.hms.room.repository.RoomRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final BedRepository bedRepository;
    private final RoomEventPublisher roomEventPublisher;
    private final String defaultHostelName;

    public RoomService(
        RoomRepository roomRepository,
        BedRepository bedRepository,
        RoomEventPublisher roomEventPublisher,
        @Value("${app.hostel.name:Main Hostel}") String defaultHostelName
    ) {
        this.roomRepository = roomRepository;
        this.bedRepository = bedRepository;
        this.roomEventPublisher = roomEventPublisher;
        this.defaultHostelName = defaultHostelName;
    }

    @Transactional
    public RoomDetailResponse createRoom(CreateRoomRequest request) {
        if (roomRepository.existsByHostelNameIgnoreCaseAndRoomNumberIgnoreCase(
            defaultHostelName, request.roomNumber())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Room " + request.roomNumber() + " already exists"
            );
        }

        Room room = new Room();
        room.setHostelName(defaultHostelName);
        room.setBlock(request.block().trim());
        room.setFloor(request.floor());
        room.setRoomNumber(request.roomNumber().trim());
        room.setRoomType(request.roomType());
        room.setCapacity(request.capacity());
        room.setOccupiedBeds(0);
        room.setMonthlyFee(request.monthlyFee());
        room.setHasAc(request.hasAc());
        room.setHasAttachedBathroom(request.hasAttachedBathroom());
        room.setDescription(request.description());
        room.setStatus(RoomStatus.AVAILABLE);

        for (int i = 1; i <= request.capacity(); i++) {
            room.addBed(new Bed("B" + i));
        }

        Room saved = roomRepository.save(room);
        return toDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<RoomSummaryResponse> listRooms(
        String hostelName,
        RoomType roomType,
        RoomStatus status,
        Boolean hasAc,
        Pageable pageable
    ) {
        String normalizedHostel = (hostelName == null || hostelName.isBlank()) ? null : hostelName.trim();
        return roomRepository.searchRooms(normalizedHostel, roomType, status, hasAc, pageable)
            .map(this::toSummaryResponse);
    }

    @Transactional(readOnly = true)
    public RoomDetailResponse getRoomById(Long roomId) {
        Room room = roomRepository.findByIdWithBeds(roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));
        return toDetailResponse(room);
    }

    @Transactional
    public RoomDetailResponse updateRoom(Long roomId, UpdateRoomRequest request) {
        Room room = roomRepository.findByIdWithBeds(roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));

        if (request.roomType() != null) {
            room.setRoomType(request.roomType());
        }
        if (request.monthlyFee() != null) {
            room.setMonthlyFee(request.monthlyFee());
        }
        if (request.hasAc() != null) {
            room.setHasAc(request.hasAc());
        }
        if (request.hasAttachedBathroom() != null) {
            room.setHasAttachedBathroom(request.hasAttachedBathroom());
        }
        if (request.description() != null) {
            room.setDescription(request.description());
        }
        if (request.status() != null) {
            if (request.status() == RoomStatus.AVAILABLE && room.getOccupiedBeds() >= room.getCapacity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Room has no available beds");
            }
            room.setStatus(request.status());
        }

        return toDetailResponse(roomRepository.save(room));
    }

    @Transactional
    public void deleteRoom(Long roomId) {
        Room room = roomRepository.findById(roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found"));

        if (room.getOccupiedBeds() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete a room with occupied beds");
        }
        roomRepository.delete(room);
    }

    @Transactional
    public BedResponse updateBedStatus(Long roomId, Long bedId, UpdateBedStatusRequest request) {
        Bed bed = bedRepository.findByIdAndRoomIdWithRoom(bedId, roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bed not found in room"));

        if (bed.getStatus() == BedStatus.OCCUPIED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vacate the bed before changing its status");
        }
        if (request.status() == BedStatus.OCCUPIED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use bed selection to mark a bed as OCCUPIED");
        }

        bed.setStatus(request.status());
        return toBedResponse(bedRepository.save(bed));
    }

    @Transactional
    public MyBedResponse selectBed(Long roomId, Long bedId, Long studentId, String studentEmail) {
        if (bedRepository.existsByStudentId(studentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student already has an allocated bed");
        }

        Bed bed = bedRepository.findByIdAndRoomIdWithRoom(bedId, roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bed not found in room"));

        Room room = bed.getRoom();
        if (room.getStatus() == RoomStatus.MAINTENANCE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Room is currently under maintenance");
        }
        if (bed.getStatus() != BedStatus.AVAILABLE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bed is not available");
        }

        Instant now = Instant.now();
        bed.setStatus(BedStatus.OCCUPIED);
        bed.setStudentId(studentId);
        bed.setStudentEmail(studentEmail);
        bed.setAllocatedAt(now);

        room.setOccupiedBeds(room.getOccupiedBeds() + 1);
        if (room.getOccupiedBeds() >= room.getCapacity()) {
            room.setStatus(RoomStatus.FULL);
        }

        bedRepository.save(bed);
        roomRepository.save(room);

        roomEventPublisher.publishRoomAllocated(new RoomAllocatedEvent(
            UUID.randomUUID().toString(),
            studentId,
            studentEmail,
            room.getId(),
            room.getHostelName(),
            room.getRoomNumber(),
            bed.getBedNumber(),
            room.getMonthlyFee(),
            now
        ));

        return toMyBedResponse(bed);
    }

    @Transactional
    public BedResponse vacateBed(Long roomId, Long bedId) {
        Bed bed = bedRepository.findByIdAndRoomIdWithRoom(bedId, roomId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bed not found in room"));

        if (bed.getStatus() != BedStatus.OCCUPIED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bed is not currently occupied");
        }

        Room room = bed.getRoom();
        bed.setStatus(BedStatus.AVAILABLE);
        bed.setStudentId(null);
        bed.setStudentEmail(null);
        bed.setAllocatedAt(null);

        room.setOccupiedBeds(Math.max(0, room.getOccupiedBeds() - 1));
        if (room.getStatus() == RoomStatus.FULL && room.getOccupiedBeds() < room.getCapacity()) {
            room.setStatus(RoomStatus.AVAILABLE);
        }

        bedRepository.save(bed);
        roomRepository.save(room);

        return toBedResponse(bed);
    }

    @Transactional(readOnly = true)
    public MyBedResponse getMyBed(Long studentId) {
        Bed bed = bedRepository.findByStudentIdWithRoom(studentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No bed allocated to this student"));
        return toMyBedResponse(bed);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSummary() {
        long totalRooms = roomRepository.count();
        long totalBeds = bedRepository.count();
        long occupiedBeds = bedRepository.countByStatus(BedStatus.OCCUPIED);
        long availableBeds = bedRepository.countByStatus(BedStatus.AVAILABLE);
        int occupancyPercent = totalBeds == 0 ? 0 : (int) Math.round((occupiedBeds * 100.0) / totalBeds);

        List<Map<String, Object>> roomTypeBreakdown = roomRepository.countByRoomType().stream()
            .map(row -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("label", String.valueOf(row[0]));
                item.put("count", ((Number) row[1]).longValue());
                return item;
            })
            .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRooms", totalRooms);
        summary.put("totalBeds", totalBeds);
        summary.put("occupiedBeds", occupiedBeds);
        summary.put("availableBeds", availableBeds);
        summary.put("occupancyPercent", occupancyPercent);
        summary.put("roomTypeBreakdown", roomTypeBreakdown);
        return summary;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicOverview() {
        long totalRooms = roomRepository.count();
        long totalBeds = bedRepository.count();
        long occupiedBeds = bedRepository.countByStatus(BedStatus.OCCUPIED);
        long availableBeds = bedRepository.countByStatus(BedStatus.AVAILABLE);

        List<RoomSummaryResponse> sampleRooms = roomRepository.findAll(org.springframework.data.domain.PageRequest.of(0, 4))
            .stream()
            .map(this::toSummaryResponse)
            .toList();

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalRooms", totalRooms);
        overview.put("totalBeds", totalBeds);
        overview.put("occupiedBeds", occupiedBeds);
        overview.put("availableBeds", availableBeds);
        overview.put("rooms", sampleRooms);
        return overview;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMySummary(Long studentId) {
        Map<String, Object> summary = new LinkedHashMap<>();
        bedRepository.findByStudentIdWithRoom(studentId).ifPresentOrElse(bed -> {
            Room room = bed.getRoom();
            summary.put("hasBed", true);
            summary.put("roomNumber", room.getRoomNumber());
            summary.put("bedNumber", bed.getBedNumber());
            summary.put("roomType", room.getRoomType().name());
            summary.put("hasAc", room.isHasAc());
            summary.put("hasAttachedBathroom", room.isHasAttachedBathroom());
            summary.put("monthlyFee", room.getMonthlyFee());
        }, () -> summary.put("hasBed", false));
        return summary;
    }

    private RoomSummaryResponse toSummaryResponse(Room room) {
        return new RoomSummaryResponse(
            room.getId(),
            room.getHostelName(),
            room.getBlock(),
            room.getFloor(),
            room.getRoomNumber(),
            room.getRoomType(),
            room.getCapacity(),
            room.getOccupiedBeds(),
            Math.max(0, room.getCapacity() - room.getOccupiedBeds()),
            room.getMonthlyFee(),
            room.isHasAc(),
            room.isHasAttachedBathroom(),
            room.getDescription(),
            room.getStatus()
        );
    }

    private RoomDetailResponse toDetailResponse(Room room) {
        List<BedResponse> bedResponses = room.getBeds().stream()
            .map(this::toBedResponse)
            .toList();

        return new RoomDetailResponse(
            room.getId(),
            room.getHostelName(),
            room.getBlock(),
            room.getFloor(),
            room.getRoomNumber(),
            room.getRoomType(),
            room.getCapacity(),
            room.getOccupiedBeds(),
            Math.max(0, room.getCapacity() - room.getOccupiedBeds()),
            room.getMonthlyFee(),
            room.isHasAc(),
            room.isHasAttachedBathroom(),
            room.getDescription(),
            room.getStatus(),
            bedResponses
        );
    }

    private BedResponse toBedResponse(Bed bed) {
        return new BedResponse(
            bed.getId(),
            bed.getBedNumber(),
            bed.getStatus(),
            bed.getStudentId(),
            bed.getStudentEmail(),
            bed.getAllocatedAt()
        );
    }

    private MyBedResponse toMyBedResponse(Bed bed) {
        Room room = bed.getRoom();
        return new MyBedResponse(
            room.getId(),
            room.getHostelName(),
            room.getBlock(),
            room.getFloor(),
            room.getRoomNumber(),
            room.getRoomType(),
            room.getMonthlyFee(),
            bed.getId(),
            bed.getBedNumber(),
            bed.getStatus(),
            bed.getAllocatedAt()
        );
    }
}
