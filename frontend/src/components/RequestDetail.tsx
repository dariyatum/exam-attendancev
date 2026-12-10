"use client";
import Link from "next/link";
import { useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import type { LateRequest } from "@/lib/types";
import { DocumentList } from "./DocumentViewer";
import { useConfirm, useToast } from "./feedback";
import { HistoryTimeline, RequestSummary } from "./LateRequestViews";
import { Alert, Button, Card, Field, LateBadge, Loading } from "./ui";

/** Full request view. The decision form shows only when `canDecide` (office, or teacher when authorised). */
export function RequestDetail({ id, backHref, canDecide, canAttachScan }: { id: number; backHref: string; canDecide: boolean; canAttachScan?: boolean }) {
  const { data: r, error, loading, setData } = useApi<LateRequest>(`/api/late-requests/${id}`);
  const toast = useToast();
  const confirm = useConfirm();
  const [comment, setComment] = useState("");
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  if (loading && !r) return <Loading />;
  if (error || !r) return <Alert tone="error">{error}</Alert>;

  const decide = async (decision: "APPROVED" | "REJECTED") => {
    setFormError(null);
    if (decision === "REJECTED" && !comment.trim()) return setFormError("Please give a reason for the rejection.");
    if (r.status !== "PENDING" && !comment.trim()) return setFormError("Changing an earlier decision requires a comment.");
    const ok = await confirm({
      title: decision === "APPROVED" ? "Approve this late request?" : "Reject this late request?",
      message: <>The student <b>{r.studentName}</b> and the supervisor will be notified. The attendance record stays <b>Late</b> with the original scanning time.</>,
      confirmLabel: decision === "APPROVED" ? "Approve" : "Reject", danger: decision === "REJECTED",
    });
    if (!ok) return;
    setBusy(true);
    try {
      setData(await api<LateRequest>(`/api/late-requests/${id}/decision`, { body: { decision, comment: comment.trim() || null } }));
      setComment(""); toast(decision === "APPROVED" ? "Request approved" : "Request rejected");
    } catch (e) { setFormError((e as Error).message); } finally { setBusy(false); }
  };

  const attach = async (file: File) => {
    const form = new FormData(); form.set("file", file);
    try { setData(await api<LateRequest>(`/api/office/late-requests/${id}/documents`, { form })); toast("Scanned copy attached"); }
    catch (e) { toast((e as Error).message, "error"); }
  };

  return (
    <div className="space-y-4">
      <Link href={backHref} className="text-sm text-brand-600">← Back to requests</Link>
      <div className="flex flex-wrap items-center gap-3"><h1 className="text-2xl font-bold">Late arrival request #{r.id}</h1><LateBadge status={r.status} /></div>
      <div className="grid gap-4 lg:grid-cols-3">
        <div className="space-y-4 lg:col-span-2">
          <Card title="Student and examination"><RequestSummary r={r} /></Card>
          <Card title="Supporting documents" actions={canAttachScan && (
            <label className="cursor-pointer rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-medium hover:bg-slate-50">
              Attach scanned paper copy
              <input type="file" hidden accept="application/pdf,image/jpeg,image/png,image/webp" onChange={(e) => e.target.files?.[0] && attach(e.target.files[0])} />
            </label>)}>
            <DocumentList docs={r.documents} />
          </Card>
        </div>
        <div className="space-y-4">
          {canDecide ? (
            <Card title={r.status === "PENDING" ? "Decision" : "Change decision"}>
              {r.status !== "PENDING" && <div className="mb-3"><Alert tone={r.status === "APPROVED" ? "success" : "error"} title={`${r.status === "APPROVED" ? "Approved" : "Rejected"} by ${r.reviewerName}`}>{r.reviewComment || "No comment."}</Alert></div>}
              <Field label={r.status === "PENDING" ? "Comment (required when rejecting)" : "Reason for changing the decision"}>
                <textarea className="input min-h-24" maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)} />
              </Field>
              {formError && <div className="mt-2"><Alert tone="error">{formError}</Alert></div>}
              <div className="mt-3 grid grid-cols-2 gap-2">
                <Button variant="success" loading={busy} disabled={r.status === "APPROVED"} onClick={() => decide("APPROVED")}>Approve</Button>
                <Button variant="danger" loading={busy} disabled={r.status === "REJECTED"} onClick={() => decide("REJECTED")}>Reject</Button>
              </div>
            </Card>
          ) : (
            <Card title="Office decision">
              {r.status === "PENDING" ? <p className="text-sm text-slate-600">Waiting for the Academic Administration Office.</p>
                : <Alert tone={r.status === "APPROVED" ? "success" : "error"} title={`${r.status === "APPROVED" ? "Approved" : "Rejected"} by ${r.reviewerName}`}>{r.reviewComment || "No comment."}</Alert>}
            </Card>
          )}
          <Card title="Approval history"><HistoryTimeline items={r.history} /></Card>
        </div>
      </div>
    </div>
  );
}
