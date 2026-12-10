"use client";
import { useState } from "react";
import { api } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import type { Subject } from "@/lib/types";
import { Modal, useToast } from "@/components/feedback";
import { Alert, Button, Card, Empty, Field, Loading, PageHeader } from "@/components/ui";

export default function SubjectsPage() {
  const { data, loading, reload } = useApi<Subject[]>("/api/admin/subjects");
  const [edit, setEdit] = useState<Subject | "new" | null>(null);
  return (
    <>
      <PageHeader title="Subjects" subtitle="Each subject gets its own examination attendance session." actions={<Button onClick={() => setEdit("new")}>+ New subject</Button>} />
      <Card padded={false}>
        {loading && !data ? <Loading /> : !data?.length ? <Empty title="No subjects yet" /> : (
          <table className="tbl"><thead><tr><th>Code</th><th>Name</th><th></th></tr></thead>
            <tbody>{data.map((s) => <tr key={s.id}><td className="font-medium">{s.code}</td><td>{s.name}</td>
              <td className="text-right"><Button size="sm" variant="ghost" onClick={() => setEdit(s)}>Edit</Button></td></tr>)}</tbody></table>
        )}
      </Card>
      {edit && <SubjectModal s={edit === "new" ? null : edit} onClose={() => setEdit(null)} onSaved={() => { setEdit(null); reload(); }} />}
    </>
  );
}

function SubjectModal({ s, onClose, onSaved }: { s: Subject | null; onClose: () => void; onSaved: () => void }) {
  const toast = useToast();
  const [f, setF] = useState({ code: s?.code || "", name: s?.name || "" });
  const [error, setError] = useState<string | null>(null);
  const save = async () => {
    try { await api(s ? `/api/admin/subjects/${s.id}` : "/api/admin/subjects", { method: s ? "PUT" : "POST", body: f }); toast("Subject saved"); onSaved(); }
    catch (e) { setError((e as Error).message); }
  };
  return (
    <Modal open onClose={onClose} title={s ? `Edit ${s.code}` : "New subject"} footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button onClick={save}>Save</Button></>}>
      <div className="space-y-3">
        <Field label="Code"><input className="input" value={f.code} onChange={(e) => setF({ ...f, code: e.target.value })} placeholder="DB201" /></Field>
        <Field label="Name"><input className="input" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} /></Field>
        {error && <Alert tone="error">{error}</Alert>}
      </div>
    </Modal>
  );
}
