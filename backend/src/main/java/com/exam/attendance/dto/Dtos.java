package com.exam.attendance.dto;

import com.exam.attendance.domain.Enums.*;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Request and response bodies of the REST API. */
public final class Dtos {
    private Dtos() {}

    // ------------------------------------------------------------------ auth & users
    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    public record LoginResponse(String token, UserDto user) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    public record UserDto(Long id, String username, String fullName, String email, RoleName role, boolean active,
                          LocalDateTime createdAt, LocalDateTime lastLoginAt,
                          Long studentId, String studentNumber, String cardUid, Boolean cardActive,
                          Long classId, String classCode, String className,
                          Long teacherId, String staffNumber, String department) {}

    public record CreateUserRequest(@NotBlank @Size(max = 60) @Pattern(regexp = "[A-Za-z0-9._-]+",
                                            message = "may only contain letters, digits, dot, dash and underscore") String username,
                                    @NotBlank @Size(max = 120) String fullName,
                                    @Email @Size(max = 120) String email,
                                    @NotNull RoleName role,
                                    @NotBlank @Size(min = 8, max = 100) String password,
                                    @Size(max = 30) String studentNumber,
                                    Long classId,
                                    @Size(max = 30) String staffNumber,
                                    @Size(max = 120) String department) {}

    public record UpdateUserRequest(@NotBlank @Size(max = 120) String fullName,
                                    @Email @Size(max = 120) String email,
                                    boolean active,
                                    Long classId,
                                    @Size(max = 120) String department) {}

    public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 100) String newPassword) {}

    // ------------------------------------------------------------------ catalog
    public record ClassDto(Long id, String code, String name, String academicYear, long studentCount) {}

    public record ClassRequest(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 120) String name,
                               @Size(max = 20) String academicYear) {}

    public record SubjectDto(Long id, String code, String name) {}

    public record SubjectRequest(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 120) String name) {}

    public record TeacherOption(Long id, String fullName, String staffNumber, String department) {}

    public record StudentOption(Long id, String fullName, String studentNumber, Long classId, String classCode) {}

    // ------------------------------------------------------------------ exam sessions
    public record SessionDto(Long id, Long subjectId, String subjectCode, String subjectName,
                             Long classId, String classCode, String className,
                             Long supervisorId, String supervisorName,
                             LocalDate examDate, LocalTime startTime, LocalTime endTime, LocalTime attendanceDeadline,
                             int lateThresholdMinutes, int checkInOpensMinutes, String room,
                             SessionStatus status, String checkInCode,
                             LocalDateTime activatedAt, LocalDateTime closedAt,
                             long registered, long present, long late, long absent) {}

    public record SessionRequest(@NotNull Long subjectId, @NotNull Long classId, Long supervisorId,
                                 @NotNull LocalDate examDate, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
                                 LocalTime attendanceDeadline,
                                 @Min(1) @Max(180) Integer lateThresholdMinutes,
                                 @Min(0) @Max(240) Integer checkInOpensMinutes,
                                 @Size(max = 60) String room) {}

    public record RegistrationRequest(List<Long> studentIds, boolean wholeClass) {}

    public record RegistrationDto(Long id, Long studentId, String studentName, String studentNumber, String classCode,
                                  LocalDateTime registeredAt, AttendanceStatus attendanceStatus) {}

    public record SessionDetail(SessionDto session, List<ReportRow> rows, LocalDateTime serverTime) {}

    // ------------------------------------------------------------------ attendance
    public record ScanRequest(@NotNull Long sessionId, @NotBlank @Size(max = 64) String cardUid, @Size(max = 10) String checkInCode) {}

    public record AttendanceDto(Long id, Long sessionId, AttendanceStatus attendanceStatus, LateRequestStatus lateRequestStatus,
                                LocalDateTime scannedAt, int minutesLate, Long lateRequestId) {}

    public record StudentExamDto(SessionDto session, AttendanceDto attendance, boolean canScan, String scanMessage,
                                 LocalDateTime checkInOpensAt, LocalDateTime deadlineAt, boolean checkInCodeRequired) {}

    /** One row per registered student per session: used by rosters and reports. */
    public record ReportRow(Long registrationId, Long attendanceId, Long studentId, String studentName, String studentNumber,
                            String classCode, String className, String subjectCode, String subjectName,
                            Long sessionId, LocalDate examDate, LocalTime startTime, String room,
                            LocalDateTime scannedAt, String attendanceStatus, int minutesLate, LateRequestStatus lateRequestStatus,
                            Long lateRequestId, String explanation, SubmissionChannel submissionChannel, LocalDateTime submittedAt,
                            String reviewerName, LocalDateTime reviewedAt, String reviewComment) {}

    public record ReportFilter(Long classId, Long subjectId, Long sessionId, LocalDate dateFrom, LocalDate dateTo,
                               String attendanceStatus, LateRequestStatus lateStatus, String q, boolean lateOnly) {}

    // ------------------------------------------------------------------ late requests
    public record DocumentDto(Long id, String originalFilename, String contentType, long sizeBytes, boolean physicalCopy,
                              String uploadedByName, LocalDateTime uploadedAt) {}

    public record HistoryDto(Long id, String action, LateRequestStatus fromStatus, LateRequestStatus toStatus, String comment,
                             String actorName, RoleName actorRole, LocalDateTime createdAt) {}

    public record LateRequestDto(Long id, Long attendanceId, Long studentId, String studentName, String studentNumber,
                                 String classCode, String className, String subjectCode, String subjectName,
                                 Long sessionId, LocalDate examDate, LocalTime startTime, String room, String supervisorName,
                                 LocalDateTime scannedAt, int minutesLate, AttendanceStatus attendanceStatus,
                                 String explanation, SubmissionChannel submissionChannel, LocalDateTime submittedAt, String submittedByName,
                                 LateRequestStatus status, String reviewerName, LocalDateTime reviewedAt, String reviewComment,
                                 List<DocumentDto> documents, List<HistoryDto> history) {}

    public record DecisionRequest(@NotNull LateRequestStatus decision, @Size(max = 1000) String comment) {}

    public record LateRequestFilter(LateRequestStatus status, Long classId, Long subjectId, Long sessionId,
                                    LocalDate date, LocalDate dateFrom, LocalDate dateTo, String q) {}

    // ------------------------------------------------------------------ misc
    public record NotificationDto(Long id, String title, String message, String link, LocalDateTime createdAt, boolean read) {}

    public record NotificationList(long unread, List<NotificationDto> items) {}

    public record AuditDto(Long id, String actorUsername, String action, String entityType, Long entityId, String details,
                           String ipAddress, LocalDateTime createdAt) {}

    public record PageDto<T>(List<T> items, int page, int size, long total) {}

    public record RulesDto(@Min(1) @Max(180) int lateThresholdMinutes,
                           @Min(0) @Max(240) int checkInOpensMinutes,
                           @Min(1) @Max(480) int deadlineMinutesAfterStart,
                           boolean requireCheckInCode, boolean teachersCanApprove, boolean autoCloseAtEnd,
                           @Min(1) @Max(10) int maxUploadMb,
                           String updatedByName, LocalDateTime updatedAt) {}

    public record OfficeStats(long pending, long approvedToday, long rejectedToday, long lateToday, long notSubmitted,
                              List<LateRequestDto> recentPending) {}

    public record AdminStats(long students, long teachers, long officeStaff, long classes, long subjects,
                             long sessionsToday, long activeSessions, long pendingRequests) {}
}
