"use client";
import Link from "next/link";
import { useApi } from "@/lib/hooks";
import { fmtDate, fmtDateTime } from "@/lib/format";
import type { LateRequest } from "@/lib/types";
import { Card, Empty, LinkButton, Loading, PageHeader, Stat } from "@/components/ui";

interface Stats { pending: number; approvedToday: number; rejectedToday: number; lateToday: number; notSubmitted: number; recentPending: LateRequest[] }

export default function OfficeHome() {
  const { data, loading } = useApi<Stats>("/api/office/stats", 20000);
  if (loading && !data) return <Loading />;
  const s = data!;
  return (
    <>
      <PageHeader title="Academic Administration Office" subtitle="Late arrival approvals for examinations"
        actions={<LinkButton href="/office/requests">Open approvals</LinkButton>} />
      <div className="mb-6 grid grid-cols-2 gap-3 lg:grid-cols-5">
        <Stat label="Pending requests" value={s.pending} tone="blue" />
        <Stat label="Approved today" value={s.approvedToday} tone="green" />
        <Stat label="Rejected today" value={s.rejectedToday} tone="red" />
        <Stat label="Late arrivals today" value={s.lateToday} tone="amber" />
        <Stat label="Late, no explanation yet" value={s.notSubmitted} hint="Students who have not submitted" />
      </div>
      <Card title="Oldest pending requests" actions={<Link href="/office/requests" className="text-sm font-medium text-brand-600">View all</Link>} padded={false}>
        {!s.recentPending.length ? <Empty title="Nothing waiting for review" /> : (
          <ul className="divide-y divide-slate-100">
            {s.recentPending.map((r) => (
              <li key={r.id}><Link href={`/office/requests/${r.id}`} className="flex flex-wrap items-center gap-3 px-4 py-3 hover:bg-slate-50">
                <div className="flex-1"><div className="font-medium">{r.studentName} <span className="text-sm font-normal text-slate-500">{r.studentNumber} · {r.classCode}</span></div>
                  <div className="text-sm text-slate-500">{r.subjectCode} · {fmtDate(r.examDate)} · {r.minutesLate} min late</div></div>
                <div className="text-xs text-slate-500">Submitted {fmtDateTime(r.submittedAt)}</div>
                <span className="text-sm font-medium text-brand-600">Review →</span>
              </Link></li>
            ))}
          </ul>
        )}
      </Card>
    </>
  );
}
