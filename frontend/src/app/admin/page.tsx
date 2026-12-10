"use client";
import { useApi } from "@/lib/hooks";
import { todayIso } from "@/lib/format";
import type { Session } from "@/lib/types";
import { SessionTable } from "@/components/SessionTable";
import { Card, LinkButton, Loading, PageHeader, Stat } from "@/components/ui";

interface Stats { students: number; teachers: number; officeStaff: number; classes: number; subjects: number; sessionsToday: number; activeSessions: number; pendingRequests: number }

export default function AdminHome() {
  const stats = useApi<Stats>("/api/admin/stats", 20000);
  const today = useApi<Session[]>(`/api/sessions?date=${todayIso()}`, 20000);
  if (stats.loading && !stats.data) return <Loading />;
  const s = stats.data!;
  return (
    <>
      <PageHeader title="System administration" actions={<LinkButton href="/admin/sessions">Manage exam sessions</LinkButton>} />
      <div className="mb-6 grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Stat label="Active students" value={s.students} /><Stat label="Teachers / supervisors" value={s.teachers} />
        <Stat label="Office staff" value={s.officeStaff} /><Stat label="Classes · Subjects" value={`${s.classes} · ${s.subjects}`} />
        <Stat label="Exam sessions today" value={s.sessionsToday} tone="blue" /><Stat label="Active now" value={s.activeSessions} tone="green" />
        <Stat label="Late requests pending" value={s.pendingRequests} tone="amber" />
      </div>
      <Card title="Today's examination sessions" padded={false}>
        {today.data ? <SessionTable sessions={today.data} href={(x) => `/admin/sessions/${x.id}`} /> : <Loading />}
      </Card>
    </>
  );
}
