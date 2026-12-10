export type Role = "STUDENT" | "TEACHER" | "OFFICE" | "ADMIN";
export type SessionStatus = "SCHEDULED" | "ACTIVE" | "CLOSED";
export type AttendanceStatus = "PRESENT" | "LATE" | "ABSENT";
export type LateStatus = "NOT_REQUIRED" | "NOT_SUBMITTED" | "PENDING" | "APPROVED" | "REJECTED";

export interface User {
  id: number; username: string; fullName: string; email: string | null; role: Role; active: boolean;
  createdAt: string; lastLoginAt: string | null;
  studentId: number | null; studentNumber: string | null; cardUid: string | null; cardActive: boolean | null;
  classId: number | null; classCode: string | null; className: string | null;
  teacherId: number | null; staffNumber: string | null; department: string | null;
}

export interface Settings { lateThresholdMinutes: number; requireCheckInCode: boolean; teachersCanApprove: boolean; maxUploadMb: number }

export interface SchoolClass { id: number; code: string; name: string; academicYear: string | null; studentCount: number }
export interface Subject { id: number; code: string; name: string }
export interface TeacherOption { id: number; fullName: string; staffNumber: string; department: string | null }
export interface StudentOption { id: number; fullName: string; studentNumber: string; classId: number; classCode: string }

export interface Session {
  id: number; subjectId: number; subjectCode: string; subjectName: string;
  classId: number; classCode: string; className: string;
  supervisorId: number | null; supervisorName: string | null;
  examDate: string; startTime: string; endTime: string; attendanceDeadline: string;
  lateThresholdMinutes: number; checkInOpensMinutes: number; room: string | null;
  status: SessionStatus; checkInCode: string | null; activatedAt: string | null; closedAt: string | null;
  registered: number; present: number; late: number; absent: number;
}

export interface Attendance {
  id: number; sessionId: number; attendanceStatus: AttendanceStatus; lateRequestStatus: LateStatus;
  scannedAt: string | null; minutesLate: number; lateRequestId: number | null;
}

export interface StudentExam {
  session: Session; attendance: Attendance | null; canScan: boolean; scanMessage: string | null;
  checkInOpensAt: string; deadlineAt: string; checkInCodeRequired: boolean;
}

export interface ReportRow {
  registrationId: number; attendanceId: number | null; studentId: number; studentName: string; studentNumber: string;
  classCode: string; className: string; subjectCode: string; subjectName: string;
  sessionId: number; examDate: string; startTime: string; room: string | null;
  scannedAt: string | null; attendanceStatus: AttendanceStatus | "NOT_RECORDED"; minutesLate: number;
  lateRequestStatus: LateStatus | null; lateRequestId: number | null; explanation: string | null;
  submissionChannel: "ONLINE" | "PHYSICAL" | null; submittedAt: string | null;
  reviewerName: string | null; reviewedAt: string | null; reviewComment: string | null;
}

export interface SessionDetail { session: Session; rows: ReportRow[]; serverTime: string }

export interface DocumentInfo {
  id: number; originalFilename: string; contentType: string; sizeBytes: number; physicalCopy: boolean;
  uploadedByName: string; uploadedAt: string;
}
export interface HistoryEntry {
  id: number; action: string; fromStatus: LateStatus | null; toStatus: LateStatus | null; comment: string | null;
  actorName: string; actorRole: Role; createdAt: string;
}
export interface LateRequest {
  id: number; attendanceId: number; studentId: number; studentName: string; studentNumber: string;
  classCode: string; className: string; subjectCode: string; subjectName: string;
  sessionId: number; examDate: string; startTime: string; room: string | null; supervisorName: string | null;
  scannedAt: string; minutesLate: number; attendanceStatus: AttendanceStatus;
  explanation: string; submissionChannel: "ONLINE" | "PHYSICAL"; submittedAt: string; submittedByName: string;
  status: LateStatus; reviewerName: string | null; reviewedAt: string | null; reviewComment: string | null;
  documents: DocumentInfo[]; history: HistoryEntry[];
}

export interface Notification { id: number; title: string; message: string; link: string | null; createdAt: string; read: boolean }
export interface AuditEntry { id: number; actorUsername: string; action: string; entityType: string | null; entityId: number | null; details: string | null; ipAddress: string | null; createdAt: string }
export interface Page<T> { items: T[]; page: number; size: number; total: number }
export interface Rules {
  lateThresholdMinutes: number; checkInOpensMinutes: number; deadlineMinutesAfterStart: number;
  requireCheckInCode: boolean; teachersCanApprove: boolean; autoCloseAtEnd: boolean; maxUploadMb: number;
  updatedByName: string | null; updatedAt: string | null;
}
export interface Registration { id: number; studentId: number; studentName: string; studentNumber: string; classCode: string; registeredAt: string; attendanceStatus: AttendanceStatus | null }
