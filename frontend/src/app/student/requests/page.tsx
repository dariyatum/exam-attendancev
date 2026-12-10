"use client";
import { useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtDate, fmtDateTime } from "@/lib/format";
import type { LateRequest } from "@/lib/types";
import { DocumentList } from "@/components/DocumentViewer";
import { HistoryTimeline } from "@/components/LateRequestViews";
import { useToast } from "@/components/feedback";
import { Alert, Card, Empty, LateBadge, Loading, PageHeader } from "@/components/ui";

export default function MyRequests() {
  const { data, loading, reload } = useApi<LateRequest[]>("/api/student/late-requests", 30000);
  if (loading && !data) return <Loading />;
  return (
    <>
      <PageHeader title="Late arrival requests" subtitle="Requests are reviewed by the Academic Administration Office." />
      {!data?.length ? <Card><Empty title="You have no late arrival requests" /></Card> : (
        <div className="space-y-4">{data.map((r) => <RequestCard key={r.id} r={r} onChange={reload} />)}</div>
      )}
    </>
  );
}

function RequestCard({ r, onChange }: { r: LateRequest; onChange: () => void }) {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const upload = async (file: File) => {
    const form = new FormData(); form.set("file", file);
    setBusy(true);
    try { await api(`/api/student/late-requests/${r.id}/documents`, { form }); toast("Document added"); onChange(); }
    catch (e) { toast((e as Error).message, "error"); } finally { setBusy(false); }
  };
  return (
    <Card title={<span>{r.subjectCode} · {r.subjectName} <span className="font-normal text-slate-500">— {fmtDate(r.examDate)}</span></span>} actions={<LateBadge status={r.status} />}>
      <div className="grid gap-6 md:grid-cols-2">
        <div className="space-y-3 text-sm">
          <div><span className="text-slate-500">Scanned:</span> {fmtDateTime(r.scannedAt, true)} ({r.minutesLate} min late)</div>
          <div><span className="text-slate-500">Your explanation</span><p className="mt-1 whitespace-pre-wrap rounded-lg bg-slate-50 p-3">{r.explanation}</p></div>
          {r.status !== "PENDING" && r.reviewerName && (
            <Alert tone={r.status === "APPROVED" ? "success" : "error"} title={`${r.status === "APPROVED" ? "Approved" : "Rejected"} by ${r.reviewerName}`}>
              {r.reviewComment || "No comment."} <span className="opacity-70">({fmtDateTime(r.reviewedAt)})</span>
            </Alert>
          )}
          <div><div className="mb-1 text-slate-500">Supporting documents</div><DocumentList docs={r.documents} /></div>
          {r.status === "PENDING" && (
            <label className="inline-block cursor-pointer text-sm font-medium text-brand-600 hover:underline">
              {busy ? "Uploading…" : "+ Add a document"}
              <input type="file" hidden accept="application/pdf,image/jpeg,image/png,image/webp" disabled={busy} onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])} />
            </label>
          )}
        </div>
        <div><div className="mb-2 text-sm text-slate-500">History</div><HistoryTimeline items={r.history} /></div>
      </div>
    </Card>
  );
}
