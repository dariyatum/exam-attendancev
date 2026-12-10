"use client";
import Link from "next/link";
import { useState } from "react";
import { qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtDateTime, fmtTime } from "@/lib/format";
import type { HistoryEntry, LateRequest, LateStatus, SchoolClass, Subject } from "@/lib/types";
import { Card, Empty, LateBadge, Loading, Tabs } from "./ui";

type StatusTab = "PENDING" | "APPROVED" | "REJECTED" | "ALL";

/** Searchable, filterable list of late requests. Rows link to `detailHref(id)`. */
export function LateRequestList({ detailHref, defaultTab = "PENDING" }: { detailHref: (id: number) => string; defaultTab?: StatusTab }) {
  const [tab, setTab] = useState<StatusTab>(defaultTab);
  const [f, setF] = useState({ classId: "", subjectId: "", date: "", q: "" });
  const classes = useApi<SchoolClass[]>("/api/lookups/classes");
  const subjects = useApi<Subject[]>("/api/lookups/subjects");
  const all = useApi<LateRequest[]>(`/api/late-requests${qs({ ...f })}`, 20000);
  const list = (all.data || []).filter((r) => tab === "ALL" || r.status === tab);
  const count = (s: LateStatus) => (all.data || []).filter((r) => r.status === s).length;
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setF({ ...f, [k]: e.target.value });

  return (
    <Card padded={false}>
      <div className="space-y-3 p-4">
        <Tabs value={tab} onChange={setTab} tabs={[["PENDING", "Pending", count("PENDING")], ["APPROVED", "Approved", count("APPROVED")],
          ["REJECTED", "Rejected", count("REJECTED")], ["ALL", "All", all.data?.length ?? 0]]} />
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <input className="input" placeholder="Search student name or ID" value={f.q} onChange={set("q")} />
          <select className="input" value={f.classId} onChange={set("classId")} aria-label="Class">
            <option value="">All classes</option>{classes.data?.map((c) => <option key={c.id} value={c.id}>{c.code}</option>)}
          </select>
          <select className="input" value={f.subjectId} onChange={set("subjectId")} aria-label="Subject">
            <option value="">All subjects</option>{subjects.data?.map((s) => <option key={s.id} value={s.id}>{s.code} – {s.name}</option>)}
          </select>
          <input type="date" className="input" value={f.date} onChange={set("date")} aria-label="Examination date" />
        </div>
      </div>
      {all.loading && !all.data ? <Loading /> : all.error ? <p className="p-4 text-red-600">{all.error}</p> : !list.length ? <Empty title="No requests here" /> : (
        <div className="overflow-x-auto">
          <table className="tbl">
            <thead><tr><th>Student</th><th>Class</th><th>Subject / exam</th><th>Scanned</th><th>Submitted</th><th>Status</th><th>Reviewed by</th><th></th></tr></thead>
            <tbody>
              {list.map((r) => (
                <tr key={r.id}>
                  <td><div className="font-medium">{r.studentName}</div><div className="text-xs text-slate-500">{r.studentNumber}</div></td>
                  <td>{r.classCode}</td>
                  <td><div>{r.subjectCode} · {r.subjectName}</div><div className="text-xs text-slate-500">{fmtDate(r.examDate)} {fmtTime(r.startTime)}</div></td>
                  <td className="whitespace-nowrap font-mono text-xs">{fmtClock(r.scannedAt)}<div className="text-amber-600">+{r.minutesLate} min</div></td>
                  <td className="whitespace-nowrap text-xs">{fmtDateTime(r.submittedAt)}{r.submissionChannel === "PHYSICAL" && <div className="text-slate-500">Paper letter</div>}</td>
                  <td><LateBadge status={r.status} /></td>
                  <td className="text-xs">{r.reviewerName ? <>{r.reviewerName}<div className="text-slate-500">{fmtDateTime(r.reviewedAt)}</div></> : "—"}</td>
                  <td><Link href={detailHref(r.id)} className="text-sm font-medium text-brand-600 hover:underline">{r.status === "PENDING" ? "Review" : "View"}</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Card>
  );
}

export function HistoryTimeline({ items }: { items: HistoryEntry[] }) {
  if (!items.length) return <p className="text-sm text-slate-500">No history yet.</p>;
  const label: Record<string, string> = { SUBMITTED: "Submitted", DOCUMENT_ADDED: "Document added", APPROVED: "Approved", REJECTED: "Rejected" };
  const dot: Record<string, string> = { APPROVED: "bg-emerald-500", REJECTED: "bg-red-500", SUBMITTED: "bg-sky-500" };
  return (
    <ol className="relative ml-2 border-l border-slate-200">
      {items.map((h) => (
        <li key={h.id} className="mb-4 ml-4">
          <span className={`absolute -left-1.5 mt-1.5 h-3 w-3 rounded-full ring-4 ring-white ${dot[h.action] || "bg-slate-400"}`} />
          <div className="text-sm font-medium">{label[h.action] || h.action}{h.fromStatus && h.toStatus && h.fromStatus !== h.toStatus && <span className="font-normal text-slate-500"> · {h.fromStatus} → {h.toStatus}</span>}</div>
          <div className="text-xs text-slate-500">{h.actorName} · {fmtDateTime(h.createdAt)}</div>
          {h.comment && <div className="mt-1 rounded bg-slate-50 px-2 py-1 text-sm text-slate-700">{h.comment}</div>}
        </li>
      ))}
    </ol>
  );
}

/** Read-only summary of a request: student, exam, scan, explanation. */
export function RequestSummary({ r }: { r: LateRequest }) {
  return (
    <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
      <div><dt className="text-slate-500">Student</dt><dd className="font-medium">{r.studentName} <span className="text-slate-500">({r.studentNumber})</span></dd></div>
      <div><dt className="text-slate-500">Class</dt><dd className="font-medium">{r.classCode} — {r.className}</dd></div>
      <div><dt className="text-slate-500">Examination</dt><dd className="font-medium">{r.subjectCode} · {r.subjectName}</dd></div>
      <div><dt className="text-slate-500">Exam date / start</dt><dd className="font-medium">{fmtDate(r.examDate)}, {fmtTime(r.startTime)}{r.room ? ` · room ${r.room}` : ""}</dd></div>
      <div><dt className="text-slate-500">Original scanning time</dt><dd className="font-mono font-medium">{fmtDateTime(r.scannedAt, true)}</dd></div>
      <div><dt className="text-slate-500">Attendance status</dt><dd className="font-medium text-amber-700">Late — {r.minutesLate} minutes after start</dd></div>
      <div><dt className="text-slate-500">Submitted</dt><dd className="font-medium">{fmtDateTime(r.submittedAt)} · {r.submissionChannel === "PHYSICAL" ? `paper letter recorded by ${r.submittedByName}` : "online by the student"}</dd></div>
      <div><dt className="text-slate-500">Supervisor</dt><dd className="font-medium">{r.supervisorName || "—"}</dd></div>
      <div className="sm:col-span-2"><dt className="text-slate-500">Explanation</dt><dd className="mt-1 whitespace-pre-wrap rounded-lg bg-slate-50 p-3">{r.explanation}</dd></div>
    </dl>
  );
}
