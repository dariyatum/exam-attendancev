"use client";
import { LateRequestList } from "@/components/LateRequestViews";
import { PageHeader } from "@/components/ui";

export default function OfficeRequests() {
  return (
    <>
      <PageHeader title="Late attendance approval management" subtitle="Review explanations and letters, then approve or reject. Every decision is recorded with the reviewer and time." />
      <LateRequestList detailHref={(id) => `/office/requests/${id}`} />
    </>
  );
}
