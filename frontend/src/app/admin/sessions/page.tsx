"use client";
import { useState } from "react";
import { api, qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { todayIso } from "@/lib/format";
import type { SchoolClass, Session, Subject, TeacherOption } from "@/lib/types";
import { SessionTable } from "@/components/SessionTable";
import { Modal, useConfirm, useToast } from "@/components/feedback";
import { Alert, Button, Card, Field, Loading, PageHeader } from "@/components/ui";

export default function AdminSessions() {
  const [f, setF] = useState({ dateFrom: "", dateTo: "", classId: "", subjectId: "", status: "" });
  const sessions = useApi<Session[]>(`/api/sessions${qs(f)}`, 15000);
  const classes = useApi<SchoolClass[]>("/api/lookups/classes");
  const subjects = useApi<Subject[]>("/api/lookups/subjects");
  const teachers = useApi<TeacherOption[]>("/api/lookups/teachers");
  const [edit, setEdit] = useState<Session | "new" | null>(null);
  const toast = useToast();
  const confirm = useConfirm();
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setF({ ...f, [k]: e.target.value });

  const act = async (s: Session, action: "activate" | "close") => {
    const ok = await confirm(action === "activate"
      ? { title: "Activate this examination session?", message: <>Registered students of <b>{s.classCode}</b> can scan for <b>{s.subjectCode}</b> from {s.checkInOpensMinutes} minutes before the start. They will be notified.</>, confirmLabel: "Activate" }
      : { title: "Close this examination session?", message: <>Every registered student without a valid scan will be marked <b>Absent</b>. This cannot be undone.</>, confirmLabel: "Close session", danger: true });
    if (!ok) return;
    try { await api(`/api/admin/sessions/${s.id}/${action}`, { method: "POST" }); toast(action === "activate" ? "Session activated" : "Session closed"); sessions.reload(); }
    catch (e) { toast((e as Error).message, "error"); }
  };

  return (
    <>
      <PageHeader title="Examination sessions" subtitle="One session per subject and class. Students must be registered to scan." actions={<Button onClick={() => setEdit("new")}>+ New exam session</Button>} />
      <Card padded={false}>
        <div className="grid gap-3 p-4 sm:grid-cols-3 lg:grid-cols-5">
          <input type="date" className="input" value={f.dateFrom} onChange={set("dateFrom")} aria-label="From date" />
          <input type="date" className="input" value={f.dateTo} onChange={set("dateTo")} aria-label="To date" />
          <select className="input" value={f.classId} onChange={set("classId")}><option value="">All classes</option>{classes.data?.map((c) => <option key={c.id} value={c.id}>{c.code}</option>)}</select>
          <select className="input" value={f.subjectId} onChange={set("subjectId")}><option value="">All subjects</option>{subjects.data?.map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</select>
          <select className="input" value={f.status} onChange={set("status")}><option value="">Any status</option><option>SCHEDULED</option><option>ACTIVE</option><option>CLOSED</option></select>
        </div>
        {sessions.loading && !sessions.data ? <Loading /> : (
          <SessionTable sessions={sessions.data || []} href={(s) => `/admin/sessions/${s.id}`} actions={(s) => <>
            {s.status === "SCHEDULED" && <><Button size="sm" variant="ghost" onClick={() => setEdit(s)}>Edit</Button><Button size="sm" variant="success" onClick={() => act(s, "activate")}>Activate</Button></>}
            {s.status !== "CLOSED" && <Button size="sm" variant="ghost" className="text-red-600" onClick={() => act(s, "close")}>Close</Button>}
          </>} />
        )}
      </Card>
      {edit && <SessionModal s={edit === "new" ? null : edit} classes={classes.data || []} subjects={subjects.data || []} teachers={teachers.data || []}
        onClose={() => setEdit(null)} onSaved={() => { setEdit(null); sessions.reload(); }} />}
    </>
  );
}

function SessionModal({ s, classes, subjects, teachers, onClose, onSaved }:
  { s: Session | null; classes: SchoolClass[]; subjects: Subject[]; teachers: TeacherOption[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast();
  const [f, setF] = useState({
    subjectId: String(s?.subjectId || subjects[0]?.id || ""), classId: String(s?.classId || classes[0]?.id || ""), supervisorId: String(s?.supervisorId || ""),
    examDate: s?.examDate || todayIso(), startTime: s?.startTime.slice(0, 5) || "08:00", endTime: s?.endTime.slice(0, 5) || "10:00",
    attendanceDeadline: s?.attendanceDeadline.slice(0, 5) || "", lateThresholdMinutes: String(s?.lateThresholdMinutes ?? ""),
    checkInOpensMinutes: String(s?.checkInOpensMinutes ?? ""), room: s?.room || "",
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setF({ ...f, [k]: e.target.value });
  const num = (v: string) => (v === "" ? null : Number(v));
  const save = async () => {
    setError(null); setBusy(true);
    const body = { ...f, subjectId: Number(f.subjectId), classId: Number(f.classId), supervisorId: num(f.supervisorId),
      attendanceDeadline: f.attendanceDeadline || null, lateThresholdMinutes: num(f.lateThresholdMinutes), checkInOpensMinutes: num(f.checkInOpensMinutes) };
    try { await api(s ? `/api/admin/sessions/${s.id}` : "/api/admin/sessions", { method: s ? "PUT" : "POST", body }); toast(s ? "Session updated" : "Session created — now register students"); onSaved(); }
    catch (e) { setError((e as Error).message); } finally { setBusy(false); }
  };
  return (
    <Modal open onClose={onClose} title={s ? "Edit examination session" : "New examination session"} wide
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button loading={busy} onClick={save}>Save</Button></>}>
      <div className="grid gap-3 sm:grid-cols-3">
        <Field label="Subject"><select className="input" value={f.subjectId} onChange={set("subjectId")}>{subjects.map((x) => <option key={x.id} value={x.id}>{x.code} – {x.name}</option>)}</select></Field>
        <Field label="Class"><select className="input" value={f.classId} onChange={set("classId")}>{classes.map((x) => <option key={x.id} value={x.id}>{x.code}</option>)}</select></Field>
        <Field label="Supervisor"><select className="input" value={f.supervisorId} onChange={set("supervisorId")}><option value="">— none —</option>{teachers.map((x) => <option key={x.id} value={x.id}>{x.fullName}</option>)}</select></Field>
        <Field label="Examination date"><input type="date" className="input" value={f.examDate} onChange={set("examDate")} /></Field>
        <Field label="Start time"><input type="time" className="input" value={f.startTime} onChange={set("startTime")} /></Field>
        <Field label="End time"><input type="time" className="input" value={f.endTime} onChange={set("endTime")} /></Field>
        <Field label="Attendance deadline" hint="No scans after this time. Empty = rule default"><input type="time" className="input" value={f.attendanceDeadline} onChange={set("attendanceDeadline")} /></Field>
        <Field label="Late after (minutes)" hint="Empty = rule default (15)"><input type="number" min={1} max={180} className="input" value={f.lateThresholdMinutes} onChange={set("lateThresholdMinutes")} /></Field>
        <Field label="Check-in opens (min before)" hint="Empty = rule default"><input type="number" min={0} max={240} className="input" value={f.checkInOpensMinutes} onChange={set("checkInOpensMinutes")} /></Field>
        <Field label="Room"><input className="input" value={f.room} onChange={set("room")} /></Field>
      </div>
      {error && <div className="mt-3"><Alert tone="error">{error}</Alert></div>}
    </Modal>
  );
}
