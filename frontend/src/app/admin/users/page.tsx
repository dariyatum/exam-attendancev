"use client";
import { useState } from "react";
import { api, qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import { fmtDateTime } from "@/lib/format";
import type { Role, SchoolClass, User } from "@/lib/types";
import { Modal, useConfirm, useToast } from "@/components/feedback";
import { Alert, Button, Card, Empty, Field, Loading, PageHeader, Tabs } from "@/components/ui";

const ROLES: [Role, string][] = [["STUDENT", "Students"], ["TEACHER", "Teachers"], ["OFFICE", "Office staff"], ["ADMIN", "Administrators"]];

export default function UsersPage() {
  const [role, setRole] = useState<Role>("STUDENT");
  const [q, setQ] = useState("");
  const [classId, setClassId] = useState("");
  const classes = useApi<SchoolClass[]>("/api/admin/classes");
  const users = useApi<User[]>(`/api/admin/users${qs({ role, q, classId: role === "STUDENT" ? classId : "" })}`);
  const [editing, setEditing] = useState<User | "new" | null>(null);
  const [pwUser, setPwUser] = useState<User | null>(null);
  const toast = useToast();
  const confirm = useConfirm();

  const cardAction = async (u: User, action: "new" | "toggle") => {
    const ok = await confirm(action === "new"
      ? { title: "Issue a replacement ID card?", message: <>The old card of <b>{u.fullName}</b> stops working immediately. Print the new card from the ID cards page.</>, confirmLabel: "Issue new card", danger: true }
      : { title: u.cardActive ? "Deactivate this ID card?" : "Reactivate this ID card?", message: <>{u.fullName}&apos;s card {u.cardActive ? "will be refused at scanning" : "will work again"}.</>, danger: !!u.cardActive });
    if (!ok) return;
    try {
      await api(action === "new" ? `/api/admin/users/${u.id}/new-card` : `/api/admin/users/${u.id}/card-active?active=${!u.cardActive}`, { method: "POST" });
      toast("Card updated"); users.reload();
    } catch (e) { toast((e as Error).message, "error"); }
  };

  return (
    <>
      <PageHeader title="Users and roles" actions={<Button onClick={() => setEditing("new")}>+ New user</Button>} />
      <Card padded={false}>
        <div className="space-y-3 p-4">
          <Tabs value={role} onChange={setRole} tabs={ROLES} />
          <div className="flex flex-wrap gap-3">
            <input className="input max-w-xs" placeholder="Search name or username" value={q} onChange={(e) => setQ(e.target.value)} />
            {role === "STUDENT" && <select className="input max-w-xs" value={classId} onChange={(e) => setClassId(e.target.value)}>
              <option value="">All classes</option>{classes.data?.map((c) => <option key={c.id} value={c.id}>{c.code}</option>)}</select>}
          </div>
        </div>
        {users.loading && !users.data ? <Loading /> : !users.data?.length ? <Empty title="No users" /> : (
          <div className="overflow-x-auto"><table className="tbl">
            <thead><tr><th>Name</th><th>Username</th>{role === "STUDENT" && <><th>Student ID</th><th>Class</th><th>Card</th></>}{role === "TEACHER" && <><th>Staff no.</th><th>Department</th></>}<th>Status</th><th>Last login</th><th></th></tr></thead>
            <tbody>{users.data.map((u) => (
              <tr key={u.id}>
                <td className="font-medium">{u.fullName}<div className="text-xs font-normal text-slate-500">{u.email}</div></td><td className="font-mono text-xs">{u.username}</td>
                {role === "STUDENT" && <><td>{u.studentNumber}</td><td>{u.classCode}</td>
                  <td className="font-mono text-xs">{u.cardUid}<div className={u.cardActive ? "text-emerald-600" : "text-red-600"}>{u.cardActive ? "active" : "deactivated"}</div></td></>}
                {role === "TEACHER" && <><td>{u.staffNumber}</td><td>{u.department || "—"}</td></>}
                <td>{u.active ? <span className="text-emerald-600">Active</span> : <span className="text-red-600">Disabled</span>}</td>
                <td className="text-xs text-slate-500">{fmtDateTime(u.lastLoginAt)}</td>
                <td className="whitespace-nowrap text-right">
                  <Button size="sm" variant="ghost" onClick={() => setEditing(u)}>Edit</Button>
                  <Button size="sm" variant="ghost" onClick={() => setPwUser(u)}>Password</Button>
                  {role === "STUDENT" && <><Button size="sm" variant="ghost" onClick={() => cardAction(u, "toggle")}>{u.cardActive ? "Block card" : "Unblock"}</Button>
                    <Button size="sm" variant="ghost" onClick={() => cardAction(u, "new")}>New card</Button></>}
                </td>
              </tr>))}</tbody>
          </table></div>
        )}
      </Card>
      {editing && <UserModal user={editing === "new" ? null : editing} defaultRole={role} classes={classes.data || []} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); users.reload(); }} />}
      {pwUser && <PasswordModal user={pwUser} onClose={() => setPwUser(null)} />}
    </>
  );
}

function UserModal({ user, defaultRole, classes, onClose, onSaved }: { user: User | null; defaultRole: Role; classes: SchoolClass[]; onClose: () => void; onSaved: () => void }) {
  const toast = useToast();
  const [f, setF] = useState({
    username: "", password: "", role: user?.role || defaultRole, fullName: user?.fullName || "", email: user?.email || "",
    studentNumber: "", classId: String(user?.classId || classes[0]?.id || ""), staffNumber: "", department: user?.department || "", active: user?.active ?? true,
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setF({ ...f, [k]: e.target.type === "checkbox" ? (e.target as HTMLInputElement).checked : e.target.value });
  const save = async () => {
    setError(null); setBusy(true);
    try {
      if (user) await api(`/api/admin/users/${user.id}`, { method: "PUT", body: { fullName: f.fullName, email: f.email || null, active: f.active, classId: f.classId ? Number(f.classId) : null, department: f.department || null } });
      else await api("/api/admin/users", { body: { ...f, email: f.email || null, classId: f.classId ? Number(f.classId) : null } });
      toast(user ? "User updated" : "User created"); onSaved();
    } catch (e) { setError((e as Error).message); } finally { setBusy(false); }
  };
  const role = user?.role || f.role;
  return (
    <Modal open onClose={onClose} title={user ? `Edit ${user.fullName}` : "New user"}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button loading={busy} onClick={save}>Save</Button></>}>
      <div className="grid gap-3 sm:grid-cols-2">
        {!user && <Field label="Role"><select className="input" value={f.role} onChange={set("role")}>{ROLES.map(([r, l]) => <option key={r} value={r}>{l.replace(/s$/, "")}</option>)}</select></Field>}
        {!user && <Field label="Username"><input className="input" value={f.username} onChange={set("username")} autoCapitalize="none" /></Field>}
        <Field label="Full name"><input className="input" value={f.fullName} onChange={set("fullName")} /></Field>
        <Field label="Email (optional)"><input className="input" type="email" value={f.email} onChange={set("email")} /></Field>
        {!user && <Field label="Initial password" hint="At least 8 characters"><input className="input" value={f.password} onChange={set("password")} /></Field>}
        {role === "STUDENT" && !user && <Field label="Student ID number"><input className="input" value={f.studentNumber} onChange={set("studentNumber")} /></Field>}
        {role === "STUDENT" && <Field label="Class"><select className="input" value={f.classId} onChange={set("classId")}>{classes.map((c) => <option key={c.id} value={c.id}>{c.code} — {c.name}</option>)}</select></Field>}
        {role === "TEACHER" && !user && <Field label="Staff number"><input className="input" value={f.staffNumber} onChange={set("staffNumber")} /></Field>}
        {role === "TEACHER" && <Field label="Department"><input className="input" value={f.department} onChange={set("department")} /></Field>}
        {user && <label className="flex items-center gap-2 text-sm font-medium sm:col-span-2"><input type="checkbox" checked={f.active} onChange={set("active")} className="h-4 w-4" /> Account active (can log in)</label>}
      </div>
      {!user && role === "STUDENT" && <p className="mt-3 text-xs text-slate-500">An ID card number is generated automatically.</p>}
      {error && <div className="mt-3"><Alert tone="error">{error}</Alert></div>}
    </Modal>
  );
}

function PasswordModal({ user, onClose }: { user: User; onClose: () => void }) {
  const toast = useToast();
  const [pw, setPw] = useState("");
  const [error, setError] = useState<string | null>(null);
  const save = async () => {
    try { await api(`/api/admin/users/${user.id}/password`, { body: { newPassword: pw } }); toast("Password reset"); onClose(); }
    catch (e) { setError((e as Error).message); }
  };
  return (
    <Modal open onClose={onClose} title={`Reset password — ${user.fullName}`} footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button onClick={save}>Reset password</Button></>}>
      <Field label="New password" hint="At least 8 characters. Give it to the user in person."><input className="input" value={pw} onChange={(e) => setPw(e.target.value)} /></Field>
      {error && <div className="mt-3"><Alert tone="error">{error}</Alert></div>}
    </Modal>
  );
}
