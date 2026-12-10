"use client";
import { useApi } from "@/lib/hooks";
import { todayIso } from "@/lib/format";
import type { Session } from "@/lib/types";
import { SessionTable } from "@/components/SessionTable";
import { Card, Loading, PageHeader, Stat } from "@/components/ui";

export default function TeacherHome() {
  const { data, loading } = useApi<Session[]>("/api/sessions", 15000);
  if (loading && !data) return <Loading />;
  const all = data || [];
  const today = todayIso();
  const active = all.filter((s) => s.status === "ACTIVE");
  const upcoming = all.filter((s) => s.status === "SCHEDULED").reverse();
  const past = all.filter((s) => s.status === "CLOSED");
  return (
    <>
      <PageHeader title="My examination sessions" subtitle="Sessions you are assigned to supervise. Open one to monitor attendance live." />
      <div className="mb-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
        <Stat label="Active now" value={active.length} tone="green" />
        <Stat label="Today" value={all.filter((s) => s.examDate === today).length} />
        <Stat label="Upcoming" value={upcoming.length} tone="blue" />
        <Stat label="Late students (all sessions)" value={all.reduce((n, s) => n + s.late, 0)} tone="amber" />
      </div>
      <div className="space-y-6">
        <Card title="Active sessions" padded={false}><SessionTable sessions={active} href={(s) => `/teacher/sessions/${s.id}`} /></Card>
        <Card title="Upcoming" padded={false}><SessionTable sessions={upcoming} href={(s) => `/teacher/sessions/${s.id}`} /></Card>
        <Card title="Closed" padded={false}><SessionTable sessions={past} href={(s) => `/teacher/sessions/${s.id}`} /></Card>
      </div>
    </>
  );
}
