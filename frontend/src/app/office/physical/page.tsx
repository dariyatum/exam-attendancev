"use client";
import { useState } from "react";
import Link from "next/link";
import { api, qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate } from "@/lib/format";
import type { LateRequest, ReportRow } from "@/lib/types";
import { Modal, useToast } from "@/components/feedback";
import { Alert, Button, Card, Empty, Field, Loading, PageHeader } from "@/components/ui";

/** For students who hand in a paper letter instead of submitting online. */
export default function PhysicalLetters() {
  const [q, setQ] = useState("");
  const { data, loading, reload } = useApi<ReportRow[]>(`/api/office/awaiting-explanation${qs({ q })}`);
  const [row, setRow] = useState<ReportRow | null>(null);
  return (
    <>
      <PageHeader title="Record a paper letter" subtitle="Late students who have not submitted online. Record the letter they handed in and attach a scanned copy if you have one." />
      <Card padded={false}>
        <div className="p-4"><input className="input max-w-sm" placeholder="Search student name or ID" value={q} onChange={(e) => setQ(e.target.value)} /></div>
        {loading && !data ? <Loading /> : !data?.length ? <Empty title="No late students waiting for an explanation" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Student</th><th>Class</th><th>Examination</th><th>Scanned</th><th></th></tr></thead>
            <tbody>{data.map((r) => (
              <tr key={r.attendanceId}>
                <td><div className="font-medium">{r.studentName}</div><div className="text-xs text-slate-500">{r.studentNumber}</div></td>
                <td>{r.classCode}</td><td>{r.subjectCode} · {fmtDate(r.examDate)}</td>
                <td className="font-mono text-xs">{fmtClock(r.scannedAt)} <span className="text-amber-600">+{r.minutesLate} min</span></td>
                <td className="text-right"><Button size="sm" onClick={() => setRow(r)}>Record letter</Button></td>
              </tr>))}</tbody>
          </table></div>
        )}
      </Card>
      {row && <RecordModal row={row} onClose={() => setRow(null)} onDone={() => { setRow(null); reload(); }} />}
    </>
  );
}

function RecordModal({ row, onClose, onDone }: { row: ReportRow; onClose: () => void; onDone: () => void }) {
  const toast = useToast();
  const [text, setText] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [created, setCreated] = useState<LateRequest | null>(null);
  const save = async () => {
    setError(null); setBusy(true);
    const form = new FormData();
    form.set("attendanceId", String(row.attendanceId)); form.set("explanation", text);
    if (file) form.set("file", file);
    try { setCreated(await api<LateRequest>("/api/office/physical-letters", { form })); toast("Letter recorded — request is now pending"); }
    catch (e) { setError((e as Error).message); } finally { setBusy(false); }
  };
  return (
    <Modal open onClose={created ? onDone : onClose} title={`Paper letter — ${row.studentName}`}
      footer={created ? <Button onClick={onDone}>Done</Button> : <><Button variant="secondary" onClick={onClose}>Cancel</Button><Button loading={busy} onClick={save}>Record letter</Button></>}>
      {created ? <Alert tone="success" title="Recorded">The request is pending. <Link className="underline" href={`/office/requests/${created.id}`}>Open it to review</Link>.</Alert> : (
        <div className="space-y-3">
          <p className="text-sm text-slate-600">{row.subjectCode} on {fmtDate(row.examDate)} · scanned {fmtClock(row.scannedAt)} ({row.minutesLate} min late)</p>
          <Field label="Explanation (as written in the letter)"><textarea className="input min-h-28" minLength={10} value={text} onChange={(e) => setText(e.target.value)} /></Field>
          <Field label="Scanned copy (optional)" hint="PDF, JPG, PNG or WEBP">
            <input type="file" accept="application/pdf,image/jpeg,image/png,image/webp" className="block w-full text-sm" onChange={(e) => setFile(e.target.files?.[0] || null)} />
          </Field>
          {error && <Alert tone="error">{error}</Alert>}
        </div>
      )}
    </Modal>
  );
}
