package com.hms.room.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
    name = "room_change_requests",
    indexes = {
        @Index(name = "idx_rcr_student_status", columnList = "studentId, status"),
        @Index(name = "idx_rcr_status_created", columnList = "status, createdAt")
    }
)
public class RoomChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long studentId;

    @Column(nullable = false, length = 150)
    private String studentEmail;

    @Column(nullable = false)
    private Long currentRoomId;

    @Column(nullable = false, length = 30)
    private String currentRoomNumber;

    @Column(nullable = false)
    private Long currentBedId;

    @Column(nullable = false, length = 20)
    private String currentBedNumber;

    @Column(nullable = false)
    private Long requestedRoomId;

    @Column(nullable = false, length = 30)
    private String requestedRoomNumber;

    @Column(nullable = false)
    private Long requestedBedId;

    @Column(nullable = false, length = 20)
    private String requestedBedNumber;

    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChangeRequestStatus status = ChangeRequestStatus.PENDING;

    @Column(length = 300)
    private String adminRemarks;

    @Column(length = 150)
    private String reviewedByEmail;

    private Instant reviewedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public RoomChangeRequest() {
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public Long getCurrentRoomId() {
        return currentRoomId;
    }

    public void setCurrentRoomId(Long currentRoomId) {
        this.currentRoomId = currentRoomId;
    }

    public String getCurrentRoomNumber() {
        return currentRoomNumber;
    }

    public void setCurrentRoomNumber(String currentRoomNumber) {
        this.currentRoomNumber = currentRoomNumber;
    }

    public Long getCurrentBedId() {
        return currentBedId;
    }

    public void setCurrentBedId(Long currentBedId) {
        this.currentBedId = currentBedId;
    }

    public String getCurrentBedNumber() {
        return currentBedNumber;
    }

    public void setCurrentBedNumber(String currentBedNumber) {
        this.currentBedNumber = currentBedNumber;
    }

    public Long getRequestedRoomId() {
        return requestedRoomId;
    }

    public void setRequestedRoomId(Long requestedRoomId) {
        this.requestedRoomId = requestedRoomId;
    }

    public String getRequestedRoomNumber() {
        return requestedRoomNumber;
    }

    public void setRequestedRoomNumber(String requestedRoomNumber) {
        this.requestedRoomNumber = requestedRoomNumber;
    }

    public Long getRequestedBedId() {
        return requestedBedId;
    }

    public void setRequestedBedId(Long requestedBedId) {
        this.requestedBedId = requestedBedId;
    }

    public String getRequestedBedNumber() {
        return requestedBedNumber;
    }

    public void setRequestedBedNumber(String requestedBedNumber) {
        this.requestedBedNumber = requestedBedNumber;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public ChangeRequestStatus getStatus() {
        return status;
    }

    public void setStatus(ChangeRequestStatus status) {
        this.status = status;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }

    public String getReviewedByEmail() {
        return reviewedByEmail;
    }

    public void setReviewedByEmail(String reviewedByEmail) {
        this.reviewedByEmail = reviewedByEmail;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
