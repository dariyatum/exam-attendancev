"use client";
import Link from "next/link";
import { useAuth } from "@/lib/auth";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtTime, todayIso } from "@/lib/format";
import type { StudentExam } from "@/lib/types";
import { Alert, AttendanceBadge, Card, Empty, LateBadge, LinkButton, Loading, PageHeader, SessionBadge } from "@/components/ui";

export default function StudentDashboard() {
  const { user } = useAuth();
  const { data, error, loading } = useApi<StudentExam[]>("/api/student/exams", 20000);
  if (loading && !data) return <Loading />;
  const exams = data || [];
  const today = todayIso();
  const todays = exams.filter((e) => e.session.examDate === today).sort((a, b) => a.session.startTime.localeCompare(b.session.startTime));
  const upcoming = exams.filter((e) => e.session.examDate > today).sort((a, b) => (a.session.examDate + a.session.startTime).localeCompare(b.session.examDate + b.session.startTime));
  const needExplanation = exams.filter((e) => e.attendance?.lateRequestStatus === "NOT_SUBMITTED");

  return (
    <>
      <PageHeader title={`Hello, ${user?.fullName.split(" ")[0]}`} subtitle={`${user?.studentNumber} · ${user?.classCode}`} />
      {error && <Alert tone="error">{error}</Alert>}
      {needExplanation.map((e) => (
        <div key={e.session.id} className="mb-4">
          <Alert tone="warning" title={`Explanation needed: ${e.session.subjectCode} on ${fmtDate(e.session.examDate)}`}>
            You were recorded as Late. Submit your reason and letter so the Academic Administration Office can review it.{" "}
            <Link className="font-semibold underline" href={`/student/scan/${e.session.id}`}>Submit explanation</Link>
          </Alert>
        </div>
      ))}

      <h2 className="mb-3 text-lg font-semibold">Today&apos;s examinations</h2>
      {!todays.length ? <Card><Empty title="No examinations today" /></Card> : (
        <div className="grid gap-4 md:grid-cols-2">
          {todays.map((e) => <ExamCard key={e.session.id} e={e} />)}
        </div>
      )}

      <h2 className="mb-3 mt-8 text-lg font-semibold">Examination schedule</h2>
      <Card padded={false}>
        {!upcoming.length ? <Empty title="No upcoming examinations" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Date</th><th>Time</th><th>Subject</th><th>Room</th><th>Status</th></tr></thead>
            <tbody>{upcoming.map((e) => (
              <tr key={e.session.id}><td className="whitespace-nowrap">{fmtDate(e.session.examDate)}</td><td>{fmtTime(e.session.startTime)}–{fmtTime(e.session.endTime)}</td>
                <td><div className="font-medium">{e.session.subjectCode}</div><div className="text-xs text-slate-500">{e.session.subjectName}</div></td>
                <td>{e.session.room || "—"}</td><td><SessionBadge status={e.session.status} /></td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
    </>
  );
}

function ExamCard({ e }: { e: StudentExam }) {
  const s = e.session;
  return (
    <Card>
      <div className="flex items-start justify-between gap-2">
        <div><div className="text-lg font-semibold">{s.subjectCode} · {s.subjectName}</div>
          <div className="text-sm text-slate-500">{fmtTime(s.startTime)}–{fmtTime(s.endTime)}{s.room ? ` · Room ${s.room}` : ""}</div></div>
        <SessionBadge status={s.status} />
      </div>
      <div className="mt-4">
        {e.attendance ? (
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <AttendanceBadge status={e.attendance.attendanceStatus} />
            {e.attendance.attendanceStatus === "LATE" && <LateBadge status={e.attendance.lateRequestStatus} />}
            {e.attendance.scannedAt && <span className="text-slate-500">Scanned at {fmtClock(e.attendance.scannedAt)}</span>}
          </div>
        ) : e.canScan ? (
          <LinkButton href={`/student/scan/${s.id}`} size="lg" className="w-full">Scan my ID card</LinkButton>
        ) : (
          <p className="text-sm text-slate-500">{e.scanMessage}</p>
        )}
      </div>
    </Card>
  );
}
