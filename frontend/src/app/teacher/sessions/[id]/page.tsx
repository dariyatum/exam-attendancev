"use client";
import Link from "next/link";
import { useParams } from "next/navigation";
import { SessionRoster } from "@/components/SessionRoster";

export default function TeacherSession() {
  const id = Number(useParams<{ id: string }>().id);
  return (
    <div className="space-y-3">
      <Link href="/teacher" className="text-sm text-brand-600">← My sessions</Link>
      <SessionRoster sessionId={id} requestLink={(rid) => `/teacher/requests/${rid}`} />
    </div>
  );
}
