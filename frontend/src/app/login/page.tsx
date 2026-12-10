"use client";
import { Suspense, useEffect, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { homeFor } from "@/lib/format";
import { Alert, Button, Field } from "@/components/ui";

const DEMO: [string, string, string][] = [
  ["s2a01", "Student@123", "Student · CS-Y2-A"], ["s2b01", "Student@123", "Student · CS-Y2-B"],
  ["teacher1", "Teacher@123", "Examination supervisor"], ["office", "Office@123", "Academic Administration Office"],
  ["admin", "Admin@123", "System administrator"],
];

function LoginForm() {
  const { login, user } = useAuth();
  const router = useRouter();
  const next = useSearchParams().get("next");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => { if (user) router.replace(next || homeFor(user.role)); }, [user, next, router]);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true); setError(null);
    try {
      const u = await login(username, password);
      const home = homeFor(u.role);
      router.replace(next && next.startsWith(home) ? next : home);
    } catch (err) { setError((err as Error).message); }
    finally { setBusy(false); }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-brand-50 via-white to-slate-100 p-4">
      <div className="w-full max-w-md">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-600 text-2xl font-bold text-white shadow-lg">✓</div>
          <h1 className="text-2xl font-bold">ExamAttend</h1>
          <p className="text-sm text-slate-500">Examination attendance management</p>
        </div>
        <form onSubmit={submit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <Field label="Username"><input className="input" value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" autoCapitalize="none" required /></Field>
          <Field label="Password"><input className="input" type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" required /></Field>
          {error && <Alert tone="error">{error}</Alert>}
          <Button type="submit" className="w-full" size="lg" loading={busy}>Log in</Button>
        </form>
        <div className="mt-4 rounded-2xl border border-slate-200 bg-white p-4 text-sm shadow-sm">
          <div className="mb-2 font-semibold text-slate-700">Demo accounts <span className="font-normal text-slate-500">(tap to fill in)</span></div>
          <div className="divide-y divide-slate-100">
            {DEMO.map(([u, p, role]) => (
              <button key={u} type="button" onClick={() => { setUsername(u); setPassword(p); }} className="flex w-full items-center justify-between py-2 text-left hover:text-brand-700">
                <span className="font-mono font-medium">{u}</span><span className="text-slate-500">{role}</span>
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

export default function LoginPage() {
  return <Suspense><LoginForm /></Suspense>;
}
