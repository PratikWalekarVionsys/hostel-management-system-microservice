package com.hms.room.controller;

import com.hms.room.config.AuthenticatedUser;
import com.hms.room.dto.CreateRoomChangeRequest;
import com.hms.room.dto.ReviewRoomChangeRequest;
import com.hms.room.dto.RoomChangeRequestResponse;
import com.hms.room.entity.ChangeRequestStatus;
import com.hms.room.service.RoomChangeService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/change-requests")
public class RoomChangeController {

    private final RoomChangeService roomChangeService;

    public RoomChangeController(RoomChangeService roomChangeService) {
        this.roomChangeService = roomChangeService;
    }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<RoomChangeRequestResponse> createChangeRequest(
        @Valid @RequestBody CreateRoomChangeRequest request,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        RoomChangeRequestResponse response = roomChangeService.createChangeRequest(
            currentUser.userId(),
            currentUser.email(),
            request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Page<RoomChangeRequestResponse>> listMyRequests(
        @PageableDefault(size = 10) Pageable pageable,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(roomChangeService.listMyRequests(currentUser.userId(), pageable));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<RoomChangeRequestResponse>> listAllRequests(
        @RequestParam(required = false) ChangeRequestStatus status,
        @PageableDefault(size = 10) Pageable pageable
    ) {
        return ResponseEntity.ok(roomChangeService.listAllRequests(status, pageable));
    }

    @PostMapping("/{requestId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoomChangeRequestResponse> approveRequest(
        @PathVariable Long requestId,
        @Valid @RequestBody(required = false) ReviewRoomChangeRequest review,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(roomChangeService.approveRequest(requestId, currentUser.email(), review));
    }

    @PostMapping("/{requestId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoomChangeRequestResponse> rejectRequest(
        @PathVariable Long requestId,
        @Valid @RequestBody(required = false) ReviewRoomChangeRequest review,
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(roomChangeService.rejectRequest(requestId, currentUser.email(), review));
    }
}
