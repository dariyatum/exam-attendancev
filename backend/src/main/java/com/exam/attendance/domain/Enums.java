package com.exam.attendance.domain;

/** Holder for the small enums used across the domain. */
public final class Enums {
    private Enums() {}

    public enum RoleName { STUDENT, TEACHER, OFFICE, ADMIN }

    public enum SessionStatus { SCHEDULED, ACTIVE, CLOSED }

    /** What happened at the door. Never changed once recorded. */
    public enum AttendanceStatus { PRESENT, LATE, ABSENT }

    /**
     * Late request workflow. NOT_SUBMITTED means the student was Late but has not sent an explanation yet.
     * PENDING / APPROVED / REJECTED are also the statuses of a {@link LateRequest}.
     */
    public enum LateRequestStatus { NOT_REQUIRED, NOT_SUBMITTED, PENDING, APPROVED, REJECTED }

    public enum SubmissionChannel { ONLINE, PHYSICAL }
}
