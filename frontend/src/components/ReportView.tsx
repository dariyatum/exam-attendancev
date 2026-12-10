"use client";
import { useMemo, useState } from "react";
import { download, qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtTime, todayIso } from "@/lib/format";
import type { ReportRow, SchoolClass, Session, Subject } from "@/lib/types";
import { useToast } from "./feedback";
import { AttendanceBadge, Button, Card, Empty, LateBadge, Loading, Stat } from "./ui";

/** Attendance / late attendance report with filters and CSV export. Scope is enforced by the server. */
export function ReportView({ lateOnlyDefault = false, title }: { lateOnlyDefault?: boolean; title: string }) {
  const toast = useToast();
  const [f, setF] = useState({
    classId: "", subjectId: "", sessionId: "", dateFrom: "", dateTo: todayIso(), attendanceStatus: "", lateStatus: "", q: "",
    lateOnly: lateOnlyDefault,
  });
  const classes = useApi<SchoolClass[]>("/api/lookups/classes");
  const subjects = useApi<Subject[]>("/api/lookups/subjects");
  const sessions = useApi<Session[]>(`/api/sessions${qs({ classId: f.classId, subjectId: f.subjectId })}`);
  const query = qs({ ...f, lateOnly: f.lateOnly || undefined });
  const rows = useApi<ReportRow[]>(`/api/reports/attendance${query}`);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setF({ ...f, [k]: e.target.type === "checkbox" ? (e.target as HTMLInputElement).checked : e.target.value });

  const totals = useMemo(() => {
    const r = rows.data || [];
    return {
      total: r.length, present: r.filter((x) => x.attendanceStatus === "PRESENT").length,
      late: r.filter((x) => x.attendanceStatus === "LATE").length, absent: r.filter((x) => x.attendanceStatus === "ABSENT").length,
      pending: r.filter((x) => x.lateRequestStatus === "PENDING").length,
    };
  }, [rows.data]);

  const exportCsv = async () => {
    try { await download(`/api/reports/attendance.csv${query}`, `${f.lateOnly ? "late-" : ""}attendance-report-${todayIso()}.csv`); }
    catch (e) { toast((e as Error).message, "error"); }
  };

  return (
    <div className="space-y-4">
      <Card title={title} actions={<>
        <Button variant="secondary" size="sm" onClick={() => window.print()}>Print</Button>
        <Button size="sm" onClick={exportCsv}>Download CSV</Button>
      </>}>
        <div className="no-print grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <select className="input" value={f.classId} onChange={set("classId")} aria-label="Class">
            <option value="">All classes</option>
            {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.code}</option>)}
          </select>
          <select className="input" value={f.subjectId} onChange={set("subjectId")} aria-label="Subject">
            <option value="">All subjects</option>
            {subjects.data?.map((s) => <option key={s.id} value={s.id}>{s.code} – {s.name}</option>)}
          </select>
          <select className="input" value={f.sessionId} onChange={set("sessionId")} aria-label="Examination session">
            <option value="">All examination sessions</option>
            {sessions.data?.map((s) => <option key={s.id} value={s.id}>{s.subjectCode} · {s.classCode} · {s.examDate} {fmtTime(s.startTime)}</option>)}
          </select>
          <input className="input" placeholder="Search student name or ID" value={f.q} onChange={set("q")} />
          <label className="flex items-center gap-2 text-sm"><span className="w-10 text-slate-500">From</span><input type="date" className="input" value={f.dateFrom} onChange={set("dateFrom")} /></label>
          <label className="flex items-center gap-2 text-sm"><span className="w-10 text-slate-500">To</span><input type="date" className="input" value={f.dateTo} onChange={set("dateTo")} /></label>
          <select className="input" value={f.attendanceStatus} onChange={set("attendanceStatus")} aria-label="Attendance status" disabled={f.lateOnly}>
            <option value="">Any attendance status</option>
            <option value="PRESENT">Present</option><option value="LATE">Late</option><option value="ABSENT">Absent</option>
            <option value="NOT_RECORDED">Not scanned (session open)</option>
          </select>
          <select className="input" value={f.lateStatus} onChange={set("lateStatus")} aria-label="Late request status">
            <option value="">Any late request status</option>
            <option value="NOT_SUBMITTED">Explanation needed</option><option value="PENDING">Pending</option>
            <option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option>
          </select>
          <label className="flex items-center gap-2 text-sm font-medium sm:col-span-2">
            <input type="checkbox" checked={f.lateOnly} onChange={set("lateOnly")} className="h-4 w-4" /> Late arrivals only
          </label>
        </div>
      </Card>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        <Stat label="Rows" value={totals.total} />
        <Stat label="Present" value={totals.present} tone="green" />
        <Stat label="Late" value={totals.late} tone="amber" />
        <Stat label="Absent" value={totals.absent} tone="red" />
        <Stat label="Late pending" value={totals.pending} tone="blue" />
      </div>

      <Card padded={false}>
        {rows.loading && !rows.data ? <Loading /> : rows.error ? <p className="p-4 text-red-600">{rows.error}</p> :
          !rows.data?.length ? <Empty title="No records match these filters" /> : (
          <div className="overflow-x-auto">
            <table className="tbl">
              <thead><tr><th>Student</th><th>Class</th><th>Subject</th><th>Exam date</th><th>Scanned</th><th>Attendance</th><th>Late request</th><th>Explanation</th><th>Decision</th></tr></thead>
              <tbody>
                {rows.data.map((r) => (
                  <tr key={r.registrationId}>
                    <td><div className="font-medium">{r.studentName}</div><div className="text-xs text-slate-500">{r.studentNumber}</div></td>
                    <td>{r.classCode}</td>
                    <td><div>{r.subjectCode}</div><div className="text-xs text-slate-500">{r.subjectName}</div></td>
                    <td className="whitespace-nowrap">{fmtDate(r.examDate)}<div className="text-xs text-slate-500">{fmtTime(r.startTime)}{r.room ? ` · ${r.room}` : ""}</div></td>
                    <td className="whitespace-nowrap font-mono text-xs">{fmtClock(r.scannedAt)}{r.minutesLate > 0 && <div className="text-amber-600">+{r.minutesLate} min</div>}</td>
                    <td><AttendanceBadge status={r.attendanceStatus} /></td>
                    <td><LateBadge status={r.lateRequestStatus} /></td>
                    <td className="max-w-xs text-xs text-slate-600">{r.explanation || "—"}</td>
                    <td className="text-xs text-slate-600">{r.reviewerName ? <>{r.reviewerName}{r.reviewComment && <div className="italic">“{r.reviewComment}”</div>}</> : "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
