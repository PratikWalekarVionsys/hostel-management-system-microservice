package com.hms.room.controller;

import com.hms.room.config.AuthenticatedUser;
import com.hms.room.dto.BedResponse;
import com.hms.room.dto.CreateRoomRequest;
import com.hms.room.dto.MyBedResponse;
import com.hms.room.dto.RoomDetailResponse;
import com.hms.room.dto.RoomSummaryResponse;
import com.hms.room.dto.UpdateBedStatusRequest;
import com.hms.room.dto.UpdateRoomRequest;
import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import com.hms.room.service.RoomService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<RoomDetailResponse> createRoom(@Valid @RequestBody CreateRoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoom(request));
    }

    @GetMapping
    public ResponseEntity<Page<RoomSummaryResponse>> listRooms(
        @RequestParam(required = false) String hostelName,
        @RequestParam(required = false) RoomType roomType,
        @RequestParam(required = false) RoomStatus status,
        @RequestParam(required = false) Boolean hasAc,
        @PageableDefault(size = 20, sort = "roomNumber") Pageable pageable
    ) {
        return ResponseEntity.ok(roomService.listRooms(hostelName, roomType, status, hasAc, pageable));
    }

    @GetMapping("/available")
    public ResponseEntity<Page<RoomSummaryResponse>> listAvailableRooms(
        @RequestParam(required = false) String hostelName,
        @RequestParam(required = false) RoomType roomType,
        @RequestParam(required = false) Boolean hasAc,
        @PageableDefault(size = 20, sort = "roomNumber") Pageable pageable
    ) {
        return ResponseEntity.ok(roomService.listRooms(hostelName, roomType, RoomStatus.AVAILABLE, hasAc, pageable));
    }

    @GetMapping("/{roomId}")
    public ResponseEntity<RoomDetailResponse> getRoomById(@PathVariable Long roomId) {
        return ResponseEntity.ok(roomService.getRoomById(roomId));
    }

    @PutMapping("/{roomId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<RoomDetailResponse> updateRoom(
        @PathVariable Long roomId,
        @Valid @RequestBody UpdateRoomRequest request
    ) {
        return ResponseEntity.ok(roomService.updateRoom(roomId, request));
    }

    @DeleteMapping("/{roomId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long roomId) {
        roomService.deleteRoom(roomId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{roomId}/beds/{bedId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<BedResponse> updateBedStatus(
        @PathVariable Long roomId,
        @PathVariable Long bedId,
        @Valid @RequestBody UpdateBedStatusRequest request
    ) {
        return ResponseEntity.ok(roomService.updateBedStatus(roomId, bedId, request));
    }

    @PostMapping("/{roomId}/beds/{bedId}/select")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<MyBedResponse> selectBed(
        @PathVariable Long roomId,
        @PathVariable Long bedId,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(roomService.selectBed(roomId, bedId, currentUser.userId(), currentUser.email()));
    }

    @PostMapping("/{roomId}/beds/{bedId}/vacate")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<BedResponse> vacateBed(
        @PathVariable Long roomId,
        @PathVariable Long bedId
    ) {
        return ResponseEntity.ok(roomService.vacateBed(roomId, bedId));
    }

    @GetMapping("/my-bed")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<MyBedResponse> getMyBed(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(roomService.getMyBed(currentUser.userId()));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<Map<String, Object>> getSummary() {
        return ResponseEntity.ok(roomService.getSummary());
    }

    @GetMapping("/my-summary")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> getMySummary(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(roomService.getMySummary(currentUser.userId()));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "room-service", "status", "UP"));
    }

    @GetMapping("/public-overview")
    public ResponseEntity<Map<String, Object>> publicOverview() {
        return ResponseEntity.ok(roomService.getPublicOverview());
    }
}
