"use client";
import Link from "next/link";
import { fmtDate, fmtTime } from "@/lib/format";
import type { Session } from "@/lib/types";
import { Empty, SessionBadge } from "./ui";

export function SessionTable({ sessions, href, actions }: { sessions: Session[]; href: (s: Session) => string; actions?: (s: Session) => React.ReactNode }) {
  if (!sessions.length) return <Empty title="No examination sessions" />;
  return (
    <div className="overflow-x-auto">
      <table className="tbl">
        <thead><tr><th>Date</th><th>Time</th><th>Subject</th><th>Class</th><th>Room</th><th>Supervisor</th><th>Status</th><th className="text-right">Present / Late / Absent</th><th></th></tr></thead>
        <tbody>
          {sessions.map((s) => (
            <tr key={s.id}>
              <td className="whitespace-nowrap">{fmtDate(s.examDate)}</td>
              <td className="whitespace-nowrap">{fmtTime(s.startTime)}–{fmtTime(s.endTime)}</td>
              <td><Link href={href(s)} className="font-medium text-brand-700 hover:underline">{s.subjectCode}</Link><div className="text-xs text-slate-500">{s.subjectName}</div></td>
              <td>{s.classCode}</td><td>{s.room || "—"}</td><td className="text-sm">{s.supervisorName || "—"}</td>
              <td><SessionBadge status={s.status} /></td>
              <td className="whitespace-nowrap text-right font-mono text-xs"><span className="text-emerald-600">{s.present}</span> / <span className="text-amber-600">{s.late}</span> / <span className="text-red-600">{s.absent}</span> <span className="text-slate-400">of {s.registered}</span></td>
              <td className="whitespace-nowrap text-right">{actions?.(s)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
