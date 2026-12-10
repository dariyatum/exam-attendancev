"use client";
import { useParams } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { RequestDetail } from "@/components/RequestDetail";

export default function TeacherRequest() {
  const id = Number(useParams<{ id: string }>().id);
  const { settings } = useAuth();
  // Teachers only decide when the administrator has explicitly enabled it in the attendance rules.
  return <RequestDetail id={id} backHref="/teacher/requests" canDecide={!!settings?.teachersCanApprove} />;
}
