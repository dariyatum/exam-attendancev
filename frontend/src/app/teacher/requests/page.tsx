"use client";
import { LateRequestList } from "@/components/LateRequestViews";
import { PageHeader } from "@/components/ui";

export default function TeacherRequests() {
  return (
    <>
      <PageHeader title="Late arrival requests" subtitle="Requests from students in your examination sessions. Decisions are made by the Academic Administration Office." />
      <LateRequestList detailHref={(id) => `/teacher/requests/${id}`} defaultTab="ALL" />
    </>
  );
}
