"use client";
import { useState } from "react";
import { qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtDateTime } from "@/lib/format";
import type { AuditEntry, Page } from "@/lib/types";
import { Button, Card, Empty, Loading, PageHeader } from "@/components/ui";

const ACTIONS = ["LOGIN", "LOGIN_FAILED", "ATTENDANCE_SCANNED", "LATE_REQUEST_SUBMITTED", "DOCUMENT_UPLOADED", "LATE_REQUEST_APPROVED", "LATE_REQUEST_REJECTED",
  "SESSION_CREATED", "SESSION_UPDATED", "SESSION_ACTIVATED", "SESSION_CLOSED", "SESSION_AUTO_CLOSED", "STUDENTS_REGISTERED", "STUDENT_UNREGISTERED",
  "USER_CREATED", "USER_UPDATED", "PASSWORD_RESET", "CARD_REISSUED", "CARD_DEACTIVATED", "RULES_UPDATED", "ATTENDANCE_REPORT_EXPORTED", "LATE_REPORT_EXPORTED"];

export default function AuditPage() {
  const [action, setAction] = useState("");
  const [q, setQ] = useState("");
  const [page, setPage] = useState(0);
  const { data, loading } = useApi<Page<AuditEntry>>(`/api/admin/audit-logs${qs({ action, q, page, size: 50 })}`);
  const pages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1;
  return (
    <>
      <PageHeader title="Audit log" subtitle="Important actions: who did what, when, and from which address." />
      <Card padded={false}>
        <div className="flex flex-wrap gap-3 p-4">
          <select className="input max-w-xs" value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }}><option value="">All actions</option>{ACTIONS.map((a) => <option key={a}>{a}</option>)}</select>
          <input className="input max-w-xs" placeholder="Search user or details" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} />
        </div>
        {loading && !data ? <Loading /> : !data?.items.length ? <Empty title="No entries" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Time</th><th>User</th><th>Action</th><th>Record</th><th>Details</th><th>IP</th></tr></thead>
            <tbody>{data.items.map((a) => (
              <tr key={a.id}><td className="whitespace-nowrap text-xs">{fmtDateTime(a.createdAt, true)}</td><td className="font-mono text-xs">{a.actorUsername}</td>
                <td className="text-xs font-semibold">{a.action}</td><td className="text-xs text-slate-500">{a.entityType}{a.entityId ? ` #${a.entityId}` : ""}</td>
                <td className="max-w-md text-xs text-slate-600">{a.details}</td><td className="font-mono text-xs text-slate-500">{a.ipAddress}</td></tr>
            ))}</tbody>
          </table></div>
        )}
        <div className="flex items-center justify-between p-4 text-sm">
          <span className="text-slate-500">{data?.total ?? 0} entries</span>
          <div className="flex items-center gap-2"><Button size="sm" variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
            <span>Page {page + 1} of {pages}</span><Button size="sm" variant="secondary" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Next</Button></div>
        </div>
      </Card>
    </>
  );
}
