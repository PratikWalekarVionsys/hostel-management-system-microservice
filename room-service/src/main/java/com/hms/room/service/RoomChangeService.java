package com.hms.room.service;

import com.hms.room.dto.CreateRoomChangeRequest;
import com.hms.room.dto.ReviewRoomChangeRequest;
import com.hms.room.dto.RoomAllocatedEvent;
import com.hms.room.dto.RoomChangeRequestResponse;
import com.hms.room.entity.Bed;
import com.hms.room.entity.BedStatus;
import com.hms.room.entity.ChangeRequestStatus;
import com.hms.room.entity.Room;
import com.hms.room.entity.RoomChangeRequest;
import com.hms.room.entity.RoomStatus;
import com.hms.room.repository.BedRepository;
import com.hms.room.repository.RoomChangeRequestRepository;
import com.hms.room.repository.RoomRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RoomChangeService {

    private final RoomChangeRequestRepository changeRequestRepository;
    private final BedRepository bedRepository;
    private final RoomRepository roomRepository;
    private final RoomEventPublisher roomEventPublisher;

    public RoomChangeService(
        RoomChangeRequestRepository changeRequestRepository,
        BedRepository bedRepository,
        RoomRepository roomRepository,
        RoomEventPublisher roomEventPublisher
    ) {
        this.changeRequestRepository = changeRequestRepository;
        this.bedRepository = bedRepository;
        this.roomRepository = roomRepository;
        this.roomEventPublisher = roomEventPublisher;
    }

    @Transactional
    public RoomChangeRequestResponse createChangeRequest(
        Long studentId,
        String studentEmail,
        CreateRoomChangeRequest request
    ) {
        if (changeRequestRepository.existsByStudentIdAndStatus(studentId, ChangeRequestStatus.PENDING)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "You already have a pending room/bed change request"
            );
        }

        Bed currentBed = bedRepository.findByStudentIdWithRoom(studentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.CONFLICT,
                "You do not have an allocated bed yet. Select a bed first."
            ));

        if (currentBed.getId().equals(request.requestedBedId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Requested bed is the same as your current bed"
            );
        }

        Bed requestedBed = bedRepository.findByIdAndRoomIdWithRoom(
            request.requestedBedId(), request.requestedRoomId()
        ).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Requested bed not found in room"));

        Room requestedRoom = requestedBed.getRoom();
        if (requestedRoom.getStatus() == RoomStatus.MAINTENANCE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested room is under maintenance");
        }
        if (requestedBed.getStatus() != BedStatus.AVAILABLE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested bed is not available");
        }

        Room currentRoom = currentBed.getRoom();
        RoomChangeRequest entity = new RoomChangeRequest();
        entity.setStudentId(studentId);
        entity.setStudentEmail(studentEmail);
        entity.setCurrentRoomId(currentRoom.getId());
        entity.setCurrentRoomNumber(currentRoom.getRoomNumber());
        entity.setCurrentBedId(currentBed.getId());
        entity.setCurrentBedNumber(currentBed.getBedNumber());
        entity.setRequestedRoomId(requestedRoom.getId());
        entity.setRequestedRoomNumber(requestedRoom.getRoomNumber());
        entity.setRequestedBedId(requestedBed.getId());
        entity.setRequestedBedNumber(requestedBed.getBedNumber());
        entity.setReason(request.reason());
        entity.setStatus(ChangeRequestStatus.PENDING);

        return toResponse(changeRequestRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public Page<RoomChangeRequestResponse> listMyRequests(Long studentId, Pageable pageable) {
        return changeRequestRepository.findByStudentIdOrderByCreatedAtDesc(studentId, pageable)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<RoomChangeRequestResponse> listAllRequests(ChangeRequestStatus status, Pageable pageable) {
        return changeRequestRepository.searchRequests(status, pageable)
            .map(this::toResponse);
    }

    @Transactional
    public RoomChangeRequestResponse approveRequest(
        Long requestId,
        String adminEmail,
        ReviewRoomChangeRequest review
    ) {
        RoomChangeRequest req = changeRequestRepository.findById(requestId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found"));

        if (req.getStatus() != ChangeRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Change request has already been reviewed");
        }

        Bed currentBed = bedRepository.findByIdAndRoomIdWithRoom(req.getCurrentBedId(), req.getCurrentRoomId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Current bed not found"));
        if (currentBed.getStatus() != BedStatus.OCCUPIED || !req.getStudentId().equals(currentBed.getStudentId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student is no longer assigned to the current bed");
        }

        Bed targetBed = bedRepository.findByIdAndRoomIdWithRoom(req.getRequestedBedId(), req.getRequestedRoomId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Requested bed not found"));
        Room targetRoom = targetBed.getRoom();
        if (targetRoom.getStatus() == RoomStatus.MAINTENANCE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested room is under maintenance");
        }
        if (targetBed.getStatus() != BedStatus.AVAILABLE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested bed is no longer available");
        }

        Room currentRoom = currentBed.getRoom();
        Instant now = Instant.now();

        // Vacate old bed
        currentBed.setStatus(BedStatus.AVAILABLE);
        currentBed.setStudentId(null);
        currentBed.setStudentEmail(null);
        currentBed.setAllocatedAt(null);
        currentRoom.setOccupiedBeds(Math.max(0, currentRoom.getOccupiedBeds() - 1));
        if (currentRoom.getStatus() == RoomStatus.FULL && currentRoom.getOccupiedBeds() < currentRoom.getCapacity()) {
            currentRoom.setStatus(RoomStatus.AVAILABLE);
        }

        // Allocate new bed
        targetBed.setStatus(BedStatus.OCCUPIED);
        targetBed.setStudentId(req.getStudentId());
        targetBed.setStudentEmail(req.getStudentEmail());
        targetBed.setAllocatedAt(now);
        targetRoom.setOccupiedBeds(targetRoom.getOccupiedBeds() + 1);
        if (targetRoom.getOccupiedBeds() >= targetRoom.getCapacity()) {
            targetRoom.setStatus(RoomStatus.FULL);
        }

        bedRepository.save(currentBed);
        bedRepository.save(targetBed);
        roomRepository.save(currentRoom);
        if (!currentRoom.getId().equals(targetRoom.getId())) {
            roomRepository.save(targetRoom);
        }

        req.setStatus(ChangeRequestStatus.APPROVED);
        req.setAdminRemarks(review != null ? review.adminRemarks() : null);
        req.setReviewedByEmail(adminEmail);
        req.setReviewedAt(now);
        RoomChangeRequest saved = changeRequestRepository.save(req);

        roomEventPublisher.publishRoomAllocated(new RoomAllocatedEvent(
            UUID.randomUUID().toString(),
            req.getStudentId(),
            req.getStudentEmail(),
            targetRoom.getId(),
            targetRoom.getHostelName(),
            targetRoom.getRoomNumber(),
            targetBed.getBedNumber(),
            targetRoom.getMonthlyFee(),
            now
        ));

        return toResponse(saved);
    }

    @Transactional
    public RoomChangeRequestResponse rejectRequest(
        Long requestId,
        String adminEmail,
        ReviewRoomChangeRequest review
    ) {
        RoomChangeRequest req = changeRequestRepository.findById(requestId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found"));

        if (req.getStatus() != ChangeRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Change request has already been reviewed");
        }

        req.setStatus(ChangeRequestStatus.REJECTED);
        req.setAdminRemarks(review != null ? review.adminRemarks() : null);
        req.setReviewedByEmail(adminEmail);
        req.setReviewedAt(Instant.now());

        return toResponse(changeRequestRepository.save(req));
    }

    private RoomChangeRequestResponse toResponse(RoomChangeRequest req) {
        return new RoomChangeRequestResponse(
            req.getId(),
            req.getStudentId(),
            req.getStudentEmail(),
            req.getCurrentRoomId(),
            req.getCurrentRoomNumber(),
            req.getCurrentBedId(),
            req.getCurrentBedNumber(),
            req.getRequestedRoomId(),
            req.getRequestedRoomNumber(),
            req.getRequestedBedId(),
            req.getRequestedBedNumber(),
            req.getReason(),
            req.getStatus(),
            req.getAdminRemarks(),
            req.getReviewedByEmail(),
            req.getReviewedAt(),
            req.getCreatedAt()
        );
    }
}
