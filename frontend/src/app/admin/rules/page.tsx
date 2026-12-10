"use client";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtDateTime } from "@/lib/format";
import type { Rules } from "@/lib/types";
import { useConfirm, useToast } from "@/components/feedback";
import { Alert, Button, Card, Field, Loading, PageHeader } from "@/components/ui";

export default function RulesPage() {
  const { data, loading, setData } = useApi<Rules>("/api/admin/rules");
  const [f, setF] = useState<Rules | null>(null);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();
  const confirm = useConfirm();
  useEffect(() => { if (data) setF(data); }, [data]);
  if (loading || !f) return <Loading />;
  const num = (k: keyof Rules) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: Number(e.target.value) });
  const bool = (k: keyof Rules) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: e.target.checked });
  const save = async () => {
    setError(null);
    if (f.teachersCanApprove && !data?.teachersCanApprove && !(await confirm({ title: "Allow teachers to approve?", message: "By default only the Academic Administration Office approves late requests. Enable this only if the institution has authorised it." }))) return;
    try { setData(await api<Rules>("/api/admin/rules", { method: "PUT", body: f })); toast("Rules saved"); }
    catch (e) { setError((e as Error).message); }
  };
  return (
    <>
      <PageHeader title="Attendance rules" subtitle={data?.updatedAt ? `Last changed by ${data.updatedByName}, ${fmtDateTime(data.updatedAt)}` : "Defaults for new examination sessions"} />
      <Card>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Late after (minutes from start)" hint="Scanning this many minutes after the start, or more, is Late."><input type="number" min={1} max={180} className="input" value={f.lateThresholdMinutes} onChange={num("lateThresholdMinutes")} /></Field>
          <Field label="Check-in opens (minutes before start)"><input type="number" min={0} max={240} className="input" value={f.checkInOpensMinutes} onChange={num("checkInOpensMinutes")} /></Field>
          <Field label="Default attendance deadline (minutes after start)" hint="No scans after this; capped at the exam end time."><input type="number" min={1} max={480} className="input" value={f.deadlineMinutesAfterStart} onChange={num("deadlineMinutesAfterStart")} /></Field>
          <Field label="Maximum upload size (MB)"><input type="number" min={1} max={10} className="input" value={f.maxUploadMb} onChange={num("maxUploadMb")} /></Field>
        </div>
        <div className="mt-5 space-y-3">
          <Toggle checked={f.requireCheckInCode} onChange={bool("requireCheckInCode")} title="Require the exam room code" text="Students must also enter the code the supervisor shows in the room, so they cannot scan from elsewhere." />
          <Toggle checked={f.autoCloseAtEnd} onChange={bool("autoCloseAtEnd")} title="Close sessions automatically at the end time" text="Students without a valid scan are then marked Absent." />
          <Toggle checked={f.teachersCanApprove} onChange={bool("teachersCanApprove")} title="Allow supervising teachers to approve late requests" text="Off by default: approval belongs to the Academic Administration Office." />
        </div>
        <p className="mt-4 text-xs text-slate-500">Changes apply to sessions created afterwards (threshold, opening and deadline are stored per session) and immediately for the switches.</p>
        {error && <div className="mt-3"><Alert tone="error">{error}</Alert></div>}
        <Button className="mt-4" onClick={save}>Save rules</Button>
      </Card>
    </>
  );
}

function Toggle({ checked, onChange, title, text }: { checked: boolean; onChange: (e: React.ChangeEvent<HTMLInputElement>) => void; title: string; text: string }) {
  return (
    <label className="flex cursor-pointer gap-3 rounded-lg border border-slate-200 p-3 hover:bg-slate-50">
      <input type="checkbox" className="mt-1 h-4 w-4" checked={checked} onChange={onChange} />
      <span><span className="block text-sm font-medium">{title}</span><span className="text-sm text-slate-500">{text}</span></span>
    </label>
  );
}
