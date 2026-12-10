"use client";
import { useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import type { SchoolClass } from "@/lib/types";
import { Modal, useToast } from "@/components/feedback";
import { Alert, Button, Card, Empty, Field, Loading, PageHeader } from "@/components/ui";

export default function ClassesPage() {
  const { data, loading, reload } = useApi<SchoolClass[]>("/api/admin/classes");
  const [edit, setEdit] = useState<SchoolClass | "new" | null>(null);
  return (
    <>
      <PageHeader title="Classes" actions={<Button onClick={() => setEdit("new")}>+ New class</Button>} />
      <Card padded={false}>
        {loading && !data ? <Loading /> : !data?.length ? <Empty title="No classes yet" /> : (
          <table className="tbl"><thead><tr><th>Code</th><th>Name</th><th>Academic year</th><th>Students</th><th></th></tr></thead>
            <tbody>{data.map((c) => <tr key={c.id}><td className="font-medium">{c.code}</td><td>{c.name}</td><td>{c.academicYear || "—"}</td><td>{c.studentCount}</td>
              <td className="text-right"><Button size="sm" variant="ghost" onClick={() => setEdit(c)}>Edit</Button></td></tr>)}</tbody></table>
        )}
      </Card>
      {edit && <ClassModal c={edit === "new" ? null : edit} onClose={() => setEdit(null)} onSaved={() => { setEdit(null); reload(); }} />}
    </>
  );
}

function ClassModal({ c, onClose, onSaved }: { c: SchoolClass | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast();
  const [f, setF] = useState({ code: c?.code || "", name: c?.name || "", academicYear: c?.academicYear || "" });
  const [error, setError] = useState<string | null>(null);
  const save = async () => {
    try { await api(c ? `/api/admin/classes/${c.id}` : "/api/admin/classes", { method: c ? "PUT" : "POST", body: f }); toast("Class saved"); onSaved(); }
    catch (e) { setError((e as Error).message); }
  };
  return (
    <Modal open onClose={onClose} title={c ? `Edit ${c.code}` : "New class"} footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button onClick={save}>Save</Button></>}>
      <div className="space-y-3">
        <Field label="Code"><input className="input" value={f.code} onChange={(e) => setF({ ...f, code: e.target.value })} placeholder="CS-Y2-A" /></Field>
        <Field label="Name"><input className="input" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} /></Field>
        <Field label="Academic year"><input className="input" value={f.academicYear} onChange={(e) => setF({ ...f, academicYear: e.target.value })} placeholder="2026-2027" /></Field>
        {error && <Alert tone="error">{error}</Alert>}
      </div>
    </Modal>
  );
}
