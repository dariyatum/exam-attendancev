"use client";
import { Suspense, useState } from "react";
import { useParams, useSearchParams } from "next/navigation";
import dynamic from "next/dynamic";
import Link from "next/link";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { useApi } from "@/lib/hooks";
import { fmtClock, fmtDate, fmtTime } from "@/lib/format";
import type { Attendance, LateRequest, StudentExam } from "@/lib/types";
import { Alert, AttendanceBadge, Button, Card, Field, LateBadge, Loading, SessionBadge } from "@/components/ui";

const QrScanner = dynamic(() => import("@/components/QrScanner"), { ssr: false });

function ScanPage() {
  const id = Number(useParams<{ id: string }>().id);
  const codeFromQr = useSearchParams().get("code") || "";
  const { data: exam, error, loading, reload } = useApi<StudentExam>(`/api/student/exams/${id}`);
  const [code, setCode] = useState(codeFromQr);
  const [codeOk, setCodeOk] = useState(!!codeFromQr);
  const [manual, setManual] = useState("");
  const [scanKey, setScanKey] = useState(0);
  const [busy, setBusy] = useState(false);
  const [scanError, setScanError] = useState<string | null>(null);
  const [result, setResult] = useState<Attendance | null>(null);

  if (loading && !exam) return <Loading />;
  if (error) return <div className="mx-auto max-w-lg"><Alert tone="error" title="Cannot open this examination">{error}</Alert>
    <Link href="/student" className="mt-4 inline-block text-brand-600">← Back to dashboard</Link></div>;
  if (!exam) return null;
  const s = exam.session;
  const att = result || exam.attendance;

  const submitScan = async (cardUid: string) => {
    setBusy(true); setScanError(null);
    try {
      const r = await api<Attendance>("/api/student/scan", { body: { sessionId: id, cardUid, checkInCode: code.trim() || null } });
      setResult(r); reload();
    } catch (e) {
      setScanError((e as Error).message);
      if (/room code/i.test((e as Error).message)) setCodeOk(false);
      setScanKey((k) => k + 1);  // restart the camera
    } finally { setBusy(false); }
  };

  return (
    <div className="mx-auto max-w-lg space-y-4">
      <Link href="/student" className="text-sm text-brand-600">← Dashboard</Link>
      <Card>
        <div className="flex items-start justify-between gap-2">
          <div>
            <h1 className="text-xl font-bold">{s.subjectCode} · {s.subjectName}</h1>
            <p className="text-sm text-slate-500">{fmtDate(s.examDate)} · {fmtTime(s.startTime)}–{fmtTime(s.endTime)}{s.room ? ` · Room ${s.room}` : ""}</p>
            <p className="mt-1 text-xs text-slate-500">Late from {s.lateThresholdMinutes} min after start · No scans after {fmtTime(s.attendanceDeadline)}</p>
          </div>
          <SessionBadge status={s.status} />
        </div>
      </Card>

      {att ? <ScanResult att={att} justScanned={!!result} onSubmitted={reload} />
        : !exam.canScan ? <Alert tone="warning" title="You cannot scan for this examination now">{exam.scanMessage}</Alert>
        : (
          <Card title={exam.checkInCodeRequired && !codeOk ? "Step 1 of 2 · Exam room code" : "Scan your student ID card"}>
            {exam.checkInCodeRequired && !codeOk ? (
              <form onSubmit={(e) => { e.preventDefault(); if (code.trim().length >= 4) setCodeOk(true); }} className="space-y-3">
                <p className="text-sm text-slate-600">Enter the code your examination supervisor shows in the room.</p>
                <input className="input text-center font-mono text-2xl uppercase tracking-[0.4em]" maxLength={10} value={code}
                  onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="CODE" autoCapitalize="characters" autoComplete="off" />
                {scanError && <Alert tone="error">{scanError}</Alert>}
                <Button type="submit" size="lg" className="w-full">Continue</Button>
              </form>
            ) : (
              <div className="space-y-4">
                <p className="text-sm text-slate-600">Hold the QR code or barcode on your student ID card in front of the camera.</p>
                {busy ? <Loading label="Verifying your card…" /> : <QrScanner key={scanKey} onResult={submitScan} />}
                {scanError && <Alert tone="error" title="Attendance not recorded">{scanError}</Alert>}
                <details className="text-sm">
                  <summary className="cursor-pointer text-slate-600">Camera not working? Type your card number</summary>
                  <form className="mt-2 flex gap-2" onSubmit={(e) => { e.preventDefault(); if (manual.trim()) submitScan(manual.trim()); }}>
                    <input className="input font-mono uppercase" placeholder="CARD-XXXXXXXXXX" value={manual} onChange={(e) => setManual(e.target.value)} />
                    <Button type="submit" loading={busy}>Submit</Button>
                  </form>
                </details>
                {exam.checkInCodeRequired && <button className="text-xs text-slate-500 underline" onClick={() => setCodeOk(false)}>Change room code ({code})</button>}
              </div>
            )}
          </Card>
        )}
    </div>
  );
}

function ScanResult({ att, justScanned, onSubmitted }: { att: Attendance; justScanned: boolean; onSubmitted: () => void }) {
  const late = att.attendanceStatus === "LATE";
  const tone = att.attendanceStatus === "PRESENT" ? "bg-emerald-600" : late ? "bg-amber-500" : "bg-red-600";
  return (
    <>
      <Card>
        <div className="py-4 text-center">
          <div className={`mx-auto mb-3 flex h-20 w-20 items-center justify-center rounded-full text-4xl text-white ${tone}`}>{late ? "⏱" : att.attendanceStatus === "PRESENT" ? "✓" : "✕"}</div>
          <h2 className="text-xl font-bold">{justScanned ? "Attendance recorded" : "Your attendance"}</h2>
          <div className="mt-2 flex items-center justify-center gap-2"><AttendanceBadge status={att.attendanceStatus} />{late && <LateBadge status={att.lateRequestStatus} />}</div>
          {att.scannedAt && <p className="mt-2 text-sm text-slate-600">Scanned at <span className="font-mono font-semibold">{fmtClock(att.scannedAt)}</span>{late && ` · ${att.minutesLate} minutes after the start`}</p>}
        </div>
      </Card>
      {late && att.lateRequestStatus === "NOT_SUBMITTED" && <LateForm attendanceId={att.id} onDone={onSubmitted} />}
      {late && att.lateRequestStatus !== "NOT_SUBMITTED" && (
        <Alert tone="info">Your late arrival request is <b>{att.lateRequestStatus.toLowerCase()}</b>. Follow it on the <Link className="underline" href="/student/requests">Late requests</Link> page.</Alert>
      )}
    </>
  );
}

function LateForm({ attendanceId, onDone }: { attendanceId: number; onDone: () => void }) {
  const { settings } = useAuth();
  const [text, setText] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState<LateRequest | null>(null);
  const maxMb = settings?.maxUploadMb ?? 5;

  if (sent) return <Alert tone="success" title="Request sent">Your explanation was sent to the Academic Administration Office. Status: Pending. You will get a notification when it is decided.</Alert>;

  const submit = async (e: React.FormEvent) => {
    e.preventDefault(); setError(null);
    if (file && file.size > maxMb * 1024 * 1024) return setError(`The file is larger than ${maxMb} MB.`);
    const form = new FormData();
    form.set("attendanceId", String(attendanceId));
    form.set("explanation", text);
    if (file) form.set("file", file);
    setBusy(true);
    try { setSent(await api<LateRequest>("/api/student/late-requests", { form })); onDone(); }
    catch (err) { setError((err as Error).message); } finally { setBusy(false); }
  };

  return (
    <Card title="Late arrival request">
      <form onSubmit={submit} className="space-y-3">
        <p className="text-sm text-slate-600">You arrived late, so you must explain why. Your request goes to the Academic Administration Office for approval. Your Late status and scanning time stay on record.</p>
        <Field label="Reason for being late"><textarea className="input min-h-28" required minLength={10} maxLength={2000} value={text} onChange={(e) => setText(e.target.value)} placeholder="Explain what happened…" /></Field>
        <Field label="Official explanation letter (optional)" hint={`PDF, JPG, PNG or WEBP, up to ${maxMb} MB. You can also hand a paper letter to the office.`}>
          <input type="file" accept="application/pdf,image/jpeg,image/png,image/webp" className="block w-full text-sm file:mr-3 file:rounded-lg file:border-0 file:bg-brand-50 file:px-3 file:py-2 file:font-medium file:text-brand-700"
            onChange={(e) => setFile(e.target.files?.[0] || null)} />
        </Field>
        {error && <Alert tone="error">{error}</Alert>}
        <Button type="submit" size="lg" className="w-full" loading={busy}>Submit explanation</Button>
      </form>
    </Card>
  );
}

export default function Page() { return <Suspense><ScanPage /></Suspense>; }
