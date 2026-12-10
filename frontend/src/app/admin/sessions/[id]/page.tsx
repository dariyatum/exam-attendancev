"use client";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtDateTime } from "@/lib/format";
import type { Registration, SessionDetail, StudentOption } from "@/lib/types";
import { SessionRoster } from "@/components/SessionRoster";
import { useConfirm, useToast } from "@/components/feedback";
import { AttendanceBadge, Button, Card, Empty } from "@/components/ui";

export default function AdminSession() {
  const id = Number(useParams<{ id: string }>().id);
  const detail = useApi<SessionDetail>(`/api/sessions/${id}`);
  const regs = useApi<Registration[]>(`/api/admin/sessions/${id}/registrations`);
  const classId = detail.data?.session.classId;
  const students = useApi<StudentOption[]>(classId ? `/api/admin/students?classId=${classId}` : null);
  const [pick, setPick] = useState("");
  const toast = useToast();
  const confirm = useConfirm();
  const closed = detail.data?.session.status === "CLOSED";
  const registeredIds = new Set((regs.data || []).map((r) => r.studentId));
  const available = (students.data || []).filter((s) => !registeredIds.has(s.id));

  const register = async (body: object) => {
    try { regs.setData(await api<Registration[]>(`/api/admin/sessions/${id}/registrations`, { body })); toast("Registration updated"); setPick(""); detail.reload(); }
    catch (e) { toast((e as Error).message, "error"); }
  };
  const remove = async (r: Registration) => {
    if (!(await confirm({ title: "Remove registration?", message: <>{r.studentName} will no longer be able to scan for this examination.</>, danger: true, confirmLabel: "Remove" }))) return;
    try { await api(`/api/admin/sessions/${id}/registrations/${r.id}`, { method: "DELETE" }); regs.reload(); detail.reload(); }
    catch (e) { toast((e as Error).message, "error"); }
  };

  return (
    <div className="space-y-4">
      <Link href="/admin/sessions" className="text-sm text-brand-600">← Examination sessions</Link>
      <SessionRoster sessionId={id} />
      <Card title={`Examination registrations (${regs.data?.length ?? 0})`} actions={!closed && <>
        <select className="input w-auto" value={pick} onChange={(e) => setPick(e.target.value)} aria-label="Student to register">
          <option value="">Add a student…</option>{available.map((s) => <option key={s.id} value={s.id}>{s.fullName} ({s.studentNumber})</option>)}
        </select>
        <Button size="sm" disabled={!pick} onClick={() => register({ studentIds: [Number(pick)], wholeClass: false })}>Register</Button>
        <Button size="sm" variant="secondary" disabled={!available.length} onClick={() => register({ wholeClass: true })}>Register whole class</Button>
      </>} padded={false}>
        <p className="px-4 pt-3 text-sm text-slate-500">Only students of this session&apos;s class can be registered, and only registered students can scan.</p>
        {!regs.data?.length ? <Empty title="No students registered yet" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Student</th><th>Class</th><th>Registered</th><th>Attendance</th><th></th></tr></thead>
            <tbody>{regs.data.map((r) => (
              <tr key={r.id}><td className="font-medium">{r.studentName}<div className="text-xs font-normal text-slate-500">{r.studentNumber}</div></td>
                <td>{r.classCode}</td><td className="text-xs">{fmtDateTime(r.registeredAt)}</td>
                <td><AttendanceBadge status={r.attendanceStatus ?? "NOT_RECORDED"} /></td>
                <td className="text-right">{!closed && !r.attendanceStatus && <Button size="sm" variant="ghost" className="text-red-600" onClick={() => remove(r)}>Remove</Button>}</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
    </div>
  );
}
