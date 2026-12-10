"use client";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { AppShell } from "@/components/AppShell";
import { useToast } from "@/components/feedback";
import { Alert, Button, Card, Field, Loading, PageHeader } from "@/components/ui";

export default function AccountPage() {
  const { user, loading } = useAuth();
  const router = useRouter();
  const toast = useToast();
  const [f, setF] = useState({ currentPassword: "", newPassword: "", confirm: "" });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (!loading && !user) router.replace("/login?next=/account"); }, [user, loading, router]);
  if (!user) return <Loading />;

  const save = async (e: React.FormEvent) => {
    e.preventDefault(); setError(null);
    if (f.newPassword !== f.confirm) return setError("The new passwords do not match.");
    setBusy(true);
    try {
      await api("/api/me/password", { body: { currentPassword: f.currentPassword, newPassword: f.newPassword } });
      toast("Password changed"); setF({ currentPassword: "", newPassword: "", confirm: "" });
    } catch (err) { setError((err as Error).message); } finally { setBusy(false); }
  };

  return (
    <AppShell>
      <PageHeader title="My account" />
      <div className="grid gap-4 lg:grid-cols-2">
        <Card title="Profile">
          <dl className="grid grid-cols-2 gap-3 text-sm">
            <div><dt className="text-slate-500">Name</dt><dd className="font-medium">{user.fullName}</dd></div>
            <div><dt className="text-slate-500">Username</dt><dd className="font-medium">{user.username}</dd></div>
            {user.studentNumber && <div><dt className="text-slate-500">Student ID</dt><dd className="font-medium">{user.studentNumber}</dd></div>}
            {user.classCode && <div><dt className="text-slate-500">Class</dt><dd className="font-medium">{user.classCode} — {user.className}</dd></div>}
            {user.staffNumber && <div><dt className="text-slate-500">Staff number</dt><dd className="font-medium">{user.staffNumber}</dd></div>}
            {user.department && <div><dt className="text-slate-500">Department</dt><dd className="font-medium">{user.department}</dd></div>}
          </dl>
        </Card>
        <Card title="Change password">
          <form onSubmit={save} className="space-y-3">
            <Field label="Current password"><input type="password" className="input" required value={f.currentPassword} onChange={(e) => setF({ ...f, currentPassword: e.target.value })} /></Field>
            <Field label="New password" hint="At least 8 characters."><input type="password" className="input" required minLength={8} value={f.newPassword} onChange={(e) => setF({ ...f, newPassword: e.target.value })} /></Field>
            <Field label="Repeat new password"><input type="password" className="input" required value={f.confirm} onChange={(e) => setF({ ...f, confirm: e.target.value })} /></Field>
            {error && <Alert tone="error">{error}</Alert>}
            <Button type="submit" loading={busy}>Save password</Button>
          </form>
        </Card>
      </div>
    </AppShell>
  );
}
