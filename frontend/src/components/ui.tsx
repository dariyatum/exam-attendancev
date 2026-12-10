"use client";
import Link from "next/link";
import type { AttendanceStatus, LateStatus, SessionStatus } from "@/lib/types";

type BtnProps = React.ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "danger" | "success" | "ghost"; size?: "sm" | "md" | "lg"; loading?: boolean;
};
const VARIANTS = {
  primary: "bg-brand-600 text-white hover:bg-brand-700 shadow-sm",
  secondary: "bg-white text-slate-700 border border-slate-300 hover:bg-slate-50 shadow-sm",
  danger: "bg-red-600 text-white hover:bg-red-700 shadow-sm",
  success: "bg-emerald-600 text-white hover:bg-emerald-700 shadow-sm",
  ghost: "text-slate-600 hover:bg-slate-100",
};
const SIZES = { sm: "px-2.5 py-1.5 text-xs", md: "px-4 py-2 text-sm", lg: "px-5 py-3 text-base" };

export function Button({ variant = "primary", size = "md", loading, className = "", children, disabled, ...rest }: BtnProps) {
  return (
    <button {...rest} disabled={disabled || loading}
      className={`inline-flex items-center justify-center gap-2 rounded-lg font-medium transition disabled:opacity-50 disabled:cursor-not-allowed ${VARIANTS[variant]} ${SIZES[size]} ${className}`}>
      {loading && <Spinner small />}{children}
    </button>
  );
}

export function LinkButton({ href, variant = "primary", size = "md", className = "", children }:
  { href: string; variant?: keyof typeof VARIANTS; size?: keyof typeof SIZES; className?: string; children: React.ReactNode }) {
  return <Link href={href} className={`inline-flex items-center justify-center gap-2 rounded-lg font-medium transition ${VARIANTS[variant]} ${SIZES[size]} ${className}`}>{children}</Link>;
}

export function Card({ title, actions, children, className = "", padded = true }:
  { title?: React.ReactNode; actions?: React.ReactNode; children: React.ReactNode; className?: string; padded?: boolean }) {
  return (
    <section className={`rounded-xl border border-slate-200 bg-white shadow-sm ${className}`}>
      {(title || actions) && (
        <header className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 px-4 py-3">
          <h2 className="font-semibold text-slate-800">{title}</h2>
          <div className="flex flex-wrap gap-2">{actions}</div>
        </header>
      )}
      <div className={padded ? "p-4" : ""}>{children}</div>
    </section>
  );
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: React.ReactNode; actions?: React.ReactNode }) {
  return (
    <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">{title}</h1>
        {subtitle && <p className="mt-1 text-sm text-slate-500">{subtitle}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-2 no-print">{actions}</div>}
    </div>
  );
}

export function Stat({ label, value, tone = "slate", hint }: { label: string; value: React.ReactNode; tone?: string; hint?: string }) {
  const tones: Record<string, string> = {
    slate: "text-slate-900", green: "text-emerald-600", amber: "text-amber-600", red: "text-red-600", blue: "text-brand-600",
  };
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
      <div className="text-sm text-slate-500">{label}</div>
      <div className={`mt-1 text-3xl font-bold ${tones[tone]}`}>{value}</div>
      {hint && <div className="mt-1 text-xs text-slate-400">{hint}</div>}
    </div>
  );
}

export function Spinner({ small }: { small?: boolean }) {
  return <span className={`inline-block animate-spin rounded-full border-2 border-current border-t-transparent ${small ? "h-3.5 w-3.5" : "h-6 w-6 text-brand-600"}`} />;
}

export function Loading({ label = "Loading…" }: { label?: string }) {
  return <div className="flex items-center justify-center gap-3 py-16 text-slate-500"><Spinner />{label}</div>;
}

export function Empty({ title, children }: { title: string; children?: React.ReactNode }) {
  return (
    <div className="py-12 text-center">
      <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-400">∅</div>
      <p className="font-medium text-slate-700">{title}</p>
      {children && <div className="mt-1 text-sm text-slate-500">{children}</div>}
    </div>
  );
}

export function Alert({ tone = "info", title, children }: { tone?: "info" | "error" | "success" | "warning"; title?: string; children?: React.ReactNode }) {
  const t = {
    info: "bg-brand-50 border-brand-100 text-brand-700",
    error: "bg-red-50 border-red-200 text-red-800",
    success: "bg-emerald-50 border-emerald-200 text-emerald-800",
    warning: "bg-amber-50 border-amber-200 text-amber-800",
  }[tone];
  return (
    <div role={tone === "error" ? "alert" : "status"} className={`rounded-lg border px-4 py-3 text-sm ${t}`}>
      {title && <div className="font-semibold">{title}</div>}
      {children && <div className={title ? "mt-0.5" : ""}>{children}</div>}
    </div>
  );
}

const pill = "inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ring-1 ring-inset";

export function AttendanceBadge({ status }: { status: AttendanceStatus | "NOT_RECORDED" | null | undefined }) {
  const m: Record<string, [string, string]> = {
    PRESENT: ["Present", "bg-emerald-50 text-emerald-700 ring-emerald-200"],
    LATE: ["Late", "bg-amber-50 text-amber-700 ring-amber-200"],
    ABSENT: ["Absent", "bg-red-50 text-red-700 ring-red-200"],
    NOT_RECORDED: ["Not scanned", "bg-slate-50 text-slate-500 ring-slate-200"],
  };
  const [label, cls] = m[status || "NOT_RECORDED"];
  return <span className={`${pill} ${cls}`}>{label}</span>;
}

export function LateBadge({ status }: { status: LateStatus | null | undefined }) {
  if (!status) return <span className="text-slate-300">—</span>;
  const m: Record<LateStatus, [string, string]> = {
    NOT_REQUIRED: ["Not required", "bg-slate-50 text-slate-500 ring-slate-200"],
    NOT_SUBMITTED: ["Explanation needed", "bg-orange-50 text-orange-700 ring-orange-200"],
    PENDING: ["Pending", "bg-sky-50 text-sky-700 ring-sky-200"],
    APPROVED: ["Approved", "bg-emerald-50 text-emerald-700 ring-emerald-200"],
    REJECTED: ["Rejected", "bg-red-50 text-red-700 ring-red-200"],
  };
  const [label, cls] = m[status];
  return <span className={`${pill} ${cls}`}>{label}</span>;
}

export function SessionBadge({ status }: { status: SessionStatus }) {
  const m: Record<SessionStatus, [string, string]> = {
    SCHEDULED: ["Scheduled", "bg-slate-50 text-slate-600 ring-slate-200"],
    ACTIVE: ["Active", "bg-emerald-50 text-emerald-700 ring-emerald-200"],
    CLOSED: ["Closed", "bg-slate-100 text-slate-500 ring-slate-200"],
  };
  const [label, cls] = m[status];
  return <span className={`${pill} ${cls}`}>{status === "ACTIVE" && <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-emerald-500" />}{label}</span>;
}

export function Field({ label, hint, children }: { label: string; hint?: string; children: React.ReactNode }) {
  return (
    <label className="block">
      <span className="label">{label}</span>
      {children}
      {hint && <span className="mt-1 block text-xs text-slate-500">{hint}</span>}
    </label>
  );
}

export function Tabs<T extends string>({ value, onChange, tabs }: { value: T; onChange: (v: T) => void; tabs: [T, string, number?][] }) {
  return (
    <div className="mb-4 flex gap-1 overflow-x-auto rounded-lg bg-slate-100 p-1">
      {tabs.map(([v, label, count]) => (
        <button key={v} onClick={() => onChange(v)}
          className={`whitespace-nowrap rounded-md px-3 py-1.5 text-sm font-medium transition ${value === v ? "bg-white text-slate-900 shadow-sm" : "text-slate-600 hover:text-slate-900"}`}>
          {label}{count !== undefined && <span className="ml-1.5 rounded-full bg-slate-200 px-1.5 text-xs">{count}</span>}
        </button>
      ))}
    </div>
  );
}
