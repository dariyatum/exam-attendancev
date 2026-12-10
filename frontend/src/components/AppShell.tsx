"use client";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { fmtDateTime, homeFor } from "@/lib/format";
import type { Notification, Role } from "@/lib/types";
import { Loading } from "./ui";

const NAV: Record<Role, [string, string][]> = {
  STUDENT: [["/student", "Dashboard"], ["/student/history", "Attendance history"], ["/student/requests", "Late requests"]],
  TEACHER: [["/teacher", "My exam sessions"], ["/teacher/requests", "Late requests"], ["/teacher/reports", "Reports"]],
  OFFICE: [["/office", "Dashboard"], ["/office/requests", "Late approvals"], ["/office/physical", "Paper letters"], ["/office/reports", "Late reports"]],
  ADMIN: [["/admin", "Dashboard"], ["/admin/sessions", "Exam sessions"], ["/admin/users", "Users"], ["/admin/classes", "Classes"],
          ["/admin/subjects", "Subjects"], ["/admin/cards", "ID cards"], ["/admin/reports", "Reports"], ["/admin/rules", "Attendance rules"], ["/admin/audit", "Audit log"]],
};
const ROLE_LABEL: Record<Role, string> = {
  STUDENT: "Student", TEACHER: "Examination Supervisor", OFFICE: "Academic Administration Office", ADMIN: "System Administrator",
};

/** Guards a role's pages and wraps them in the navigation layout. */
export function RoleLayout({ role, children }: { role: Role; children: React.ReactNode }) {
  const { user, loading } = useAuth();
  const router = useRouter();
  const path = usePathname();
  useEffect(() => {
    if (loading) return;
    if (!user) router.replace(`/login?next=${encodeURIComponent(path)}`);
    else if (user.role !== role) router.replace(homeFor(user.role));
  }, [user, loading, role, router, path]);
  if (loading || !user || user.role !== role) return <Loading />;
  return <AppShell>{children}</AppShell>;
}

export function AppShell({ children }: { children: React.ReactNode }) {
  const { user, logout } = useAuth();
  const path = usePathname();
  const [menu, setMenu] = useState(false);
  useEffect(() => setMenu(false), [path]);
  if (!user) return null;
  const nav = NAV[user.role];
  const active = (href: string) => path === href || (href !== nav[0][0] && path.startsWith(href + "/"));

  const links = (
    <nav className="flex flex-col gap-0.5">
      {nav.map(([href, label]) => (
        <Link key={href} href={href}
          className={`rounded-lg px-3 py-2 text-sm font-medium ${active(href) ? "bg-brand-50 text-brand-700" : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"}`}>
          {label}
        </Link>
      ))}
      <Link href="/account" className={`mt-2 rounded-lg px-3 py-2 text-sm font-medium ${path === "/account" ? "bg-brand-50 text-brand-700" : "text-slate-600 hover:bg-slate-100"}`}>My account</Link>
    </nav>
  );

  return (
    <div className="min-h-screen lg:pl-64">
      <aside className="no-print fixed inset-y-0 left-0 hidden w-64 flex-col border-r border-slate-200 bg-white p-4 lg:flex">
        <Brand />
        <div className="mt-6 flex-1 overflow-y-auto">{links}</div>
        <UserBox name={user.fullName} role={ROLE_LABEL[user.role]} onLogout={logout} />
      </aside>

      <header className="no-print sticky top-0 z-30 flex items-center gap-3 border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur">
        <button className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 lg:hidden" onClick={() => setMenu(!menu)} aria-label="Menu">☰</button>
        <div className="lg:hidden"><Brand compact /></div>
        <div className="ml-auto flex items-center gap-2">
          <span className="hidden text-sm text-slate-500 sm:inline">{ROLE_LABEL[user.role]}</span>
          <NotificationBell />
        </div>
      </header>

      {menu && (
        <div className="no-print fixed inset-0 z-40 bg-slate-900/30 lg:hidden" onClick={() => setMenu(false)}>
          <div className="h-full w-72 bg-white p-4 shadow-xl" onClick={(e) => e.stopPropagation()}>
            <Brand />
            <div className="mt-6">{links}</div>
            <div className="mt-6"><UserBox name={user.fullName} role={ROLE_LABEL[user.role]} onLogout={logout} /></div>
          </div>
        </div>
      )}

      <main className="mx-auto max-w-7xl p-4 sm:p-6">{children}</main>
    </div>
  );
}

function Brand({ compact }: { compact?: boolean }) {
  return (
    <div className="flex items-center gap-2">
      <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 text-lg font-bold text-white">✓</div>
      {!compact ? <div className="leading-tight"><div className="font-bold">ExamAttend</div><div className="text-xs text-slate-500">Examination attendance</div></div>
        : <div className="font-bold">ExamAttend</div>}
    </div>
  );
}

function UserBox({ name, role, onLogout }: { name: string; role: string; onLogout: () => void }) {
  return (
    <div className="rounded-lg border border-slate-200 p-3">
      <div className="truncate text-sm font-semibold">{name}</div>
      <div className="truncate text-xs text-slate-500">{role}</div>
      <button onClick={onLogout} className="mt-2 text-sm font-medium text-red-600 hover:underline">Log out</button>
    </div>
  );
}

function NotificationBell() {
  const [data, setData] = useState<{ unread: number; items: Notification[] }>({ unread: 0, items: [] });
  const [open, setOpen] = useState(false);
  const router = useRouter();
  const load = () => api<{ unread: number; items: Notification[] }>("/api/notifications").then(setData).catch(() => {});
  useEffect(() => { load(); const t = setInterval(load, 30000); return () => clearInterval(t); }, []);

  const openItem = async (n: Notification) => {
    if (!n.read) await api(`/api/notifications/${n.id}/read`, { method: "POST" }).catch(() => {});
    setOpen(false); load();
    if (n.link) router.push(n.link);
  };
  return (
    <div className="relative">
      <button onClick={() => setOpen(!open)} className="relative rounded-lg p-2 text-slate-600 hover:bg-slate-100" aria-label="Notifications">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/></svg>
        {data.unread > 0 && <span className="absolute -right-0.5 -top-0.5 min-w-5 rounded-full bg-red-600 px-1 text-center text-xs font-bold text-white">{data.unread}</span>}
      </button>
      {open && (
        <div className="absolute right-0 z-50 mt-2 w-[min(22rem,calc(100vw-2rem))] overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl">
          <div className="flex items-center justify-between border-b border-slate-100 px-4 py-2.5">
            <span className="font-semibold">Notifications</span>
            {data.unread > 0 && <button className="text-xs font-medium text-brand-600" onClick={() => api("/api/notifications/read-all", { method: "POST" }).then(load)}>Mark all read</button>}
          </div>
          <div className="max-h-96 overflow-y-auto">
            {data.items.length === 0 && <p className="px-4 py-6 text-center text-sm text-slate-500">No notifications.</p>}
            {data.items.map((n) => (
              <button key={n.id} onClick={() => openItem(n)} className={`block w-full border-b border-slate-50 px-4 py-3 text-left hover:bg-slate-50 ${n.read ? "" : "bg-brand-50/50"}`}>
                <div className="flex items-start gap-2">
                  {!n.read && <span className="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-brand-600" />}
                  <div><div className="text-sm font-medium">{n.title}</div><div className="text-sm text-slate-600">{n.message}</div>
                    <div className="mt-0.5 text-xs text-slate-400">{fmtDateTime(n.createdAt)}</div></div>
                </div>
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
