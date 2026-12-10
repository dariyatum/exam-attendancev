"use client";
import { useMemo, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { download } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtDateTime, fmtTime } from "@/lib/format";
import type { SessionDetail } from "@/lib/types";
import { useToast } from "./feedback";
import { AttendanceBadge, Button, Card, Empty, LateBadge, Loading, SessionBadge, Stat, Tabs } from "./ui";

type Filter = "ALL" | "PRESENT" | "LATE" | "ABSENT" | "NOT_RECORDED";

/** Live attendance monitor for one examination session (supervisor, office and admin views). */
export function SessionRoster({ sessionId, actions, requestLink }:
  { sessionId: number; actions?: React.ReactNode; requestLink?: (requestId: number) => string }) {
  const { data, error, loading } = useApi<SessionDetail>(`/api/sessions/${sessionId}`, 5000);
  const [filter, setFilter] = useState<Filter>("ALL");
  const [showCode, setShowCode] = useState(false);
  const toast = useToast();
  const rows = useMemo(() => (data?.rows || []).filter((r) => filter === "ALL" || r.attendanceStatus === filter), [data, filter]);

  if (loading && !data) return <Loading />;
  if (error && !data) return <p className="text-red-600">{error}</p>;
  if (!data) return null;
  const s = data.session;
  const notScanned = data.rows.filter((r) => r.attendanceStatus === "NOT_RECORDED").length;

  return (
    <div className="space-y-4">
      <Card>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-2"><h1 className="text-2xl font-bold">{s.subjectCode} · {s.subjectName}</h1><SessionBadge status={s.status} /></div>
            <p className="mt-1 text-slate-600">{s.classCode} — {s.className}</p>
            <dl className="mt-3 grid grid-cols-2 gap-x-8 gap-y-1 text-sm sm:grid-cols-3">
              <div><dt className="text-slate-500">Date</dt><dd className="font-medium">{fmtDate(s.examDate)}</dd></div>
              <div><dt className="text-slate-500">Time</dt><dd className="font-medium">{fmtTime(s.startTime)} – {fmtTime(s.endTime)}</dd></div>
              <div><dt className="text-slate-500">Room</dt><dd className="font-medium">{s.room || "—"}</dd></div>
              <div><dt className="text-slate-500">Late from</dt><dd className="font-medium">{s.lateThresholdMinutes} min after start</dd></div>
              <div><dt className="text-slate-500">Attendance deadline</dt><dd className="font-medium">{fmtTime(s.attendanceDeadline)}</dd></div>
              <div><dt className="text-slate-500">Supervisor</dt><dd className="font-medium">{s.supervisorName || "—"}</dd></div>
            </dl>
            {s.closedAt && <p className="mt-2 text-xs text-slate-500">Closed {fmtDateTime(s.closedAt)}</p>}
          </div>
          <div className="flex flex-col items-end gap-2 no-print">
            {s.status === "ACTIVE" && s.checkInCode && (
              <button onClick={() => setShowCode(true)} className="rounded-xl border-2 border-dashed border-brand-600 bg-brand-50 px-5 py-3 text-center">
                <div className="text-xs font-medium text-brand-700">Exam room code — show to students</div>
                <div className="font-mono text-3xl font-bold tracking-[0.3em] text-brand-700">{s.checkInCode}</div>
              </button>
            )}
            <div className="flex flex-wrap justify-end gap-2">
              {actions}
              <Button variant="secondary" size="sm" onClick={() => download(`/api/reports/attendance.csv?sessionId=${s.id}`, `attendance-${s.subjectCode}-${s.classCode}-${s.examDate}.csv`).catch((e) => toast(e.message, "error"))}>Download CSV</Button>
            </div>
          </div>
        </div>
      </Card>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        <Stat label="Registered" value={s.registered} />
        <Stat label="Present" value={s.present} tone="green" />
        <Stat label="Late" value={s.late} tone="amber" />
        <Stat label="Absent" value={s.absent} tone="red" />
        <Stat label="Not scanned yet" value={notScanned} hint={s.status === "CLOSED" ? undefined : "Become Absent when the session closes"} />
      </div>

      <Card padded={false}>
        <div className="px-4 pt-4">
          <Tabs value={filter} onChange={setFilter} tabs={[["ALL", "All", data.rows.length], ["PRESENT", "Present", s.present], ["LATE", "Late", s.late],
            ["ABSENT", "Absent", s.absent], ["NOT_RECORDED", "Not scanned", notScanned]]} />
        </div>
        {!rows.length ? <Empty title="No students in this list" /> : (
          <div className="overflow-x-auto">
            <table className="tbl">
              <thead><tr><th>Student</th><th>Scanning time</th><th>Attendance</th><th>Late request</th><th>Explanation</th><th>Office decision</th></tr></thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.registrationId}>
                    <td><div className="font-medium">{r.studentName}</div><div className="text-xs text-slate-500">{r.studentNumber}</div></td>
                    <td className="font-mono text-xs">{fmtClock(r.scannedAt)}{r.minutesLate > 0 && <div className="text-amber-600">+{r.minutesLate} min</div>}</td>
                    <td><AttendanceBadge status={r.attendanceStatus} /></td>
                    <td><LateBadge status={r.lateRequestStatus} />
                      {r.lateRequestId && requestLink && <a href={requestLink(r.lateRequestId)} className="ml-2 text-xs font-medium text-brand-600 hover:underline">Open</a>}</td>
                    <td className="max-w-xs text-xs text-slate-600">{r.explanation || "—"}</td>
                    <td className="text-xs">{r.reviewerName ? <><div className="font-medium">{r.reviewerName}</div><div className="text-slate-500">{fmtDateTime(r.reviewedAt)}</div>
                      {r.reviewComment && <div className="italic text-slate-600">“{r.reviewComment}”</div>}</> : "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {showCode && s.checkInCode && (
        <div className="fixed inset-0 z-50 flex flex-col items-center justify-center gap-6 bg-white p-6 text-center" onClick={() => setShowCode(false)}>
          <h2 className="text-3xl font-bold">{s.subjectCode} · {s.subjectName} — {s.classCode}</h2>
          <p className="text-lg text-slate-600">Open ExamAttend on your phone, choose this exam, enter the code, then scan your student ID card.</p>
          <QRCodeSVG value={`${location.origin}/student/scan/${s.id}?code=${s.checkInCode}`} size={260} />
          <div className="font-mono text-7xl font-bold tracking-[0.3em] text-brand-700">{s.checkInCode}</div>
          <p className="text-sm text-slate-400">Tap anywhere to close</p>
        </div>
      )}
    </div>
  );
}
