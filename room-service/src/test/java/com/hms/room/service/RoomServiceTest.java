package com.hms.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hms.room.dto.BedResponse;
import com.hms.room.dto.CreateRoomRequest;
import com.hms.room.dto.MyBedResponse;
import com.hms.room.dto.RoomDetailResponse;
import com.hms.room.entity.Bed;
import com.hms.room.entity.BedStatus;
import com.hms.room.entity.Room;
import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import com.hms.room.repository.BedRepository;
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
class RoomServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private BedRepository bedRepository;

    @Mock
    private RoomEventPublisher roomEventPublisher;

    private RoomService roomService;

    private Room room;
    private Bed bed1;

    @BeforeEach
    void setUp() {
        roomService = new RoomService(roomRepository, bedRepository, roomEventPublisher, "Main Hostel");
        room = new Room();
        ReflectionTestUtils.setField(room, "id", 10L);
        room.setHostelName("Boys Hostel A");
        room.setBlock("A");
        room.setFloor(1);
        room.setRoomNumber("101");
        room.setRoomType(RoomType.DOUBLE);
        room.setCapacity(2);
        room.setOccupiedBeds(1);
        room.setMonthlyFee(new BigDecimal("5000.00"));
        room.setStatus(RoomStatus.AVAILABLE);

        bed1 = new Bed("B1");
        ReflectionTestUtils.setField(bed1, "id", 100L);
        room.addBed(bed1);
    }

    @Test
    void createRoom_shouldGenerateBedsAndReturnResponse() {
        CreateRoomRequest request = new CreateRoomRequest(
            "A", 1, "102", RoomType.TRIPLE, 3,
            new BigDecimal("4500.00"), true, false, "Corner room"
        );
        when(roomRepository.existsByHostelNameIgnoreCaseAndRoomNumberIgnoreCase("Main Hostel", "102"))
            .thenReturn(false);
        when(roomRepository.save(any(Room.class))).thenAnswer(inv -> {
            Room saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            return saved;
        });

        RoomDetailResponse response = roomService.createRoom(request);

        assertThat(response.id()).isEqualTo(11L);
        assertThat(response.hostelName()).isEqualTo("Main Hostel");
        assertThat(response.capacity()).isEqualTo(3);
        assertThat(response.availableBeds()).isEqualTo(3);
        assertThat(response.beds()).extracting(BedResponse::bedNumber).containsExactly("B1", "B2", "B3");
    }

    @Test
    void createRoom_shouldThrowConflict_whenRoomAlreadyExistsInHostel() {
        CreateRoomRequest request = new CreateRoomRequest(
            "A", 1, "101", RoomType.DOUBLE, 2,
            new BigDecimal("5000.00"), false, false, null
        );
        when(roomRepository.existsByHostelNameIgnoreCaseAndRoomNumberIgnoreCase("Main Hostel", "101"))
            .thenReturn(true);

        assertThatThrownBy(() -> roomService.createRoom(request))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void selectBed_shouldAllocateBedAndMarkRoomFull_whenLastBedSelected() {
        when(bedRepository.existsByStudentId(7L)).thenReturn(false);
        when(bedRepository.findByIdAndRoomIdWithRoom(100L, 10L)).thenReturn(Optional.of(bed1));

        MyBedResponse response = roomService.selectBed(10L, 100L, 7L, "student@hms.com");

        assertThat(response.bedNumber()).isEqualTo("B1");
        assertThat(response.bedStatus()).isEqualTo(BedStatus.OCCUPIED);
        assertThat(room.getOccupiedBeds()).isEqualTo(2);
        assertThat(room.getStatus()).isEqualTo(RoomStatus.FULL);
    }

    @Test
    void selectBed_shouldThrowConflict_whenStudentAlreadyHasBed() {
        when(bedRepository.existsByStudentId(7L)).thenReturn(true);

        assertThatThrownBy(() -> roomService.selectBed(10L, 100L, 7L, "student@hms.com"))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void selectBed_shouldThrowConflict_whenBedIsNotAvailable() {
        bed1.setStatus(BedStatus.MAINTENANCE);
        when(bedRepository.existsByStudentId(7L)).thenReturn(false);
        when(bedRepository.findByIdAndRoomIdWithRoom(100L, 10L)).thenReturn(Optional.of(bed1));

        assertThatThrownBy(() -> roomService.selectBed(10L, 100L, 7L, "student@hms.com"))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void vacateBed_shouldFreeBedAndReopenRoom() {
        bed1.setStatus(BedStatus.OCCUPIED);
        bed1.setStudentId(7L);
        bed1.setStudentEmail("student@hms.com");
        room.setOccupiedBeds(2);
        room.setStatus(RoomStatus.FULL);
        when(bedRepository.findByIdAndRoomIdWithRoom(100L, 10L)).thenReturn(Optional.of(bed1));

        BedResponse response = roomService.vacateBed(10L, 100L);

        assertThat(response.status()).isEqualTo(BedStatus.AVAILABLE);
        assertThat(response.studentId()).isNull();
        assertThat(room.getOccupiedBeds()).isEqualTo(1);
        assertThat(room.getStatus()).isEqualTo(RoomStatus.AVAILABLE);
    }
}
