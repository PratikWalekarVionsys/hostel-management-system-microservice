package com.hms.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.room.dto.CreateRoomChangeRequest;
import com.hms.room.dto.ReviewRoomChangeRequest;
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
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class RoomChangeServiceTest {

    @Mock
    private RoomChangeRequestRepository changeRequestRepository;

    @Mock
    private BedRepository bedRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomEventPublisher roomEventPublisher;

    @InjectMocks
    private RoomChangeService roomChangeService;

    private Room currentRoom;
    private Bed currentBed;
    private Room targetRoom;
    private Bed targetBed;

    @BeforeEach
    void setUp() {
        currentRoom = new Room();
        ReflectionTestUtils.setField(currentRoom, "id", 1L);
        currentRoom.setHostelName("Boys Hostel A");
        currentRoom.setRoomNumber("101");
        currentRoom.setCapacity(1);
        currentRoom.setOccupiedBeds(1);
        currentRoom.setStatus(RoomStatus.FULL);
        currentRoom.setMonthlyFee(new BigDecimal("5000.00"));

        currentBed = new Bed("B1");
        ReflectionTestUtils.setField(currentBed, "id", 10L);
        currentBed.setStatus(BedStatus.OCCUPIED);
        currentBed.setStudentId(7L);
        currentBed.setStudentEmail("john@hms.com");
        currentRoom.addBed(currentBed);

        targetRoom = new Room();
        ReflectionTestUtils.setField(targetRoom, "id", 2L);
        targetRoom.setHostelName("Boys Hostel A");
        targetRoom.setRoomNumber("102");
        targetRoom.setCapacity(2);
        targetRoom.setOccupiedBeds(0);
        targetRoom.setStatus(RoomStatus.AVAILABLE);
        targetRoom.setMonthlyFee(new BigDecimal("6000.00"));

        targetBed = new Bed("B1");
        ReflectionTestUtils.setField(targetBed, "id", 20L);
        targetBed.setStatus(BedStatus.AVAILABLE);
        targetRoom.addBed(targetBed);
    }

    @Test
    void createChangeRequest_shouldSavePendingRequest_whenValid() {
        when(changeRequestRepository.existsByStudentIdAndStatus(7L, ChangeRequestStatus.PENDING))
            .thenReturn(false);
        when(bedRepository.findByStudentIdWithRoom(7L)).thenReturn(Optional.of(currentBed));
        when(bedRepository.findByIdAndRoomIdWithRoom(20L, 2L)).thenReturn(Optional.of(targetBed));
        when(changeRequestRepository.save(any(RoomChangeRequest.class))).thenAnswer(inv -> {
            RoomChangeRequest saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 50L);
            return saved;
        });

        RoomChangeRequestResponse response = roomChangeService.createChangeRequest(
            7L, "john@hms.com", new CreateRoomChangeRequest(2L, 20L, "Need quieter room")
        );

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.status()).isEqualTo(ChangeRequestStatus.PENDING);
        assertThat(response.currentRoomNumber()).isEqualTo("101");
        assertThat(response.requestedRoomNumber()).isEqualTo("102");
    }

    @Test
    void createChangeRequest_shouldThrowConflict_whenStudentAlreadyHasPendingRequest() {
        when(changeRequestRepository.existsByStudentIdAndStatus(7L, ChangeRequestStatus.PENDING))
            .thenReturn(true);

        assertThatThrownBy(() -> roomChangeService.createChangeRequest(
            7L, "john@hms.com", new CreateRoomChangeRequest(2L, 20L, "Reason")
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createChangeRequest_shouldThrowConflict_whenRequestingSameBed() {
        when(changeRequestRepository.existsByStudentIdAndStatus(7L, ChangeRequestStatus.PENDING))
            .thenReturn(false);
        when(bedRepository.findByStudentIdWithRoom(7L)).thenReturn(Optional.of(currentBed));

        assertThatThrownBy(() -> roomChangeService.createChangeRequest(
            7L, "john@hms.com", new CreateRoomChangeRequest(1L, 10L, "Same")
        ))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void approveRequest_shouldMoveStudentToNewBedAndUpdateRooms() {
        RoomChangeRequest req = new RoomChangeRequest();
        ReflectionTestUtils.setField(req, "id", 50L);
        req.setStudentId(7L);
        req.setStudentEmail("john@hms.com");
        req.setCurrentRoomId(1L);
        req.setCurrentBedId(10L);
        req.setRequestedRoomId(2L);
        req.setRequestedBedId(20L);
        req.setStatus(ChangeRequestStatus.PENDING);

        when(changeRequestRepository.findById(50L)).thenReturn(Optional.of(req));
        when(bedRepository.findByIdAndRoomIdWithRoom(10L, 1L)).thenReturn(Optional.of(currentBed));
        when(bedRepository.findByIdAndRoomIdWithRoom(20L, 2L)).thenReturn(Optional.of(targetBed));
        when(changeRequestRepository.save(any(RoomChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RoomChangeRequestResponse response = roomChangeService.approveRequest(
            50L, "admin@hms.com", new ReviewRoomChangeRequest("Approved")
        );

        assertThat(response.status()).isEqualTo(ChangeRequestStatus.APPROVED);
        assertThat(currentBed.getStatus()).isEqualTo(BedStatus.AVAILABLE);
        assertThat(currentBed.getStudentId()).isNull();
        assertThat(currentRoom.getOccupiedBeds()).isZero();
        assertThat(currentRoom.getStatus()).isEqualTo(RoomStatus.AVAILABLE);

        assertThat(targetBed.getStatus()).isEqualTo(BedStatus.OCCUPIED);
        assertThat(targetBed.getStudentId()).isEqualTo(7L);
        assertThat(targetRoom.getOccupiedBeds()).isEqualTo(1);
        verify(roomEventPublisher).publishRoomAllocated(any());
    }

    @Test
    void rejectRequest_shouldKeepStudentInSameBedAndMarkRejected() {
        RoomChangeRequest req = new RoomChangeRequest();
        ReflectionTestUtils.setField(req, "id", 50L);
        req.setStudentId(7L);
        req.setStatus(ChangeRequestStatus.PENDING);

        when(changeRequestRepository.findById(50L)).thenReturn(Optional.of(req));
        when(changeRequestRepository.save(any(RoomChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        RoomChangeRequestResponse response = roomChangeService.rejectRequest(
            50L, "admin@hms.com", new ReviewRoomChangeRequest("Room reserved")
        );

        assertThat(response.status()).isEqualTo(ChangeRequestStatus.REJECTED);
        assertThat(response.adminRemarks()).isEqualTo("Room reserved");
        assertThat(currentBed.getStatus()).isEqualTo(BedStatus.OCCUPIED);
        assertThat(currentBed.getStudentId()).isEqualTo(7L);
    }
}
