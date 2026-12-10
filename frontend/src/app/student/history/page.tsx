"use client";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtTime } from "@/lib/format";
import type { StudentExam } from "@/lib/types";
import { AttendanceBadge, Card, Empty, LateBadge, Loading, PageHeader, SessionBadge, Stat } from "@/components/ui";

export default function History() {
  const { data, loading } = useApi<StudentExam[]>("/api/student/exams");
  if (loading && !data) return <Loading />;
  const past = (data || []).filter((e) => e.attendance || e.session.status !== "SCHEDULED");
  const n = (s: string) => past.filter((e) => e.attendance?.attendanceStatus === s).length;
  return (
    <>
      <PageHeader title="Attendance history" subtitle="Every examination session has its own record." />
      <div className="mb-4 grid grid-cols-3 gap-3"><Stat label="Present" value={n("PRESENT")} tone="green" /><Stat label="Late" value={n("LATE")} tone="amber" /><Stat label="Absent" value={n("ABSENT")} tone="red" /></div>
      <Card padded={false}>
        {!past.length ? <Empty title="No attendance yet" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Date</th><th>Subject</th><th>Session</th><th>Scanning time</th><th>Attendance</th><th>Late request</th></tr></thead>
            <tbody>{past.map((e) => (
              <tr key={e.session.id}>
                <td className="whitespace-nowrap">{fmtDate(e.session.examDate)}<div className="text-xs text-slate-500">{fmtTime(e.session.startTime)}</div></td>
                <td><div className="font-medium">{e.session.subjectCode}</div><div className="text-xs text-slate-500">{e.session.subjectName}</div></td>
                <td><SessionBadge status={e.session.status} /></td>
                <td className="font-mono text-xs">{fmtClock(e.attendance?.scannedAt)}</td>
                <td><AttendanceBadge status={e.attendance?.attendanceStatus ?? "NOT_RECORDED"} /></td>
                <td>{e.attendance?.attendanceStatus === "LATE" ? <LateBadge status={e.attendance.lateRequestStatus} /> : "—"}</td>
              </tr>))}</tbody>
          </table></div>
        )}
      </Card>
    </>
  );
}
