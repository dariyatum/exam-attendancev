const pad = (n: number) => String(n).padStart(2, "0");

/** "2026-12-10" -> "Thu, 10 Dec 2026" (parsed as a local date, not UTC). */
export function fmtDate(d?: string | null) {
  if (!d) return "—";
  const [y, m, day] = d.slice(0, 10).split("-").map(Number);
  return new Date(y, m - 1, day).toLocaleDateString(undefined, { weekday: "short", day: "numeric", month: "short", year: "numeric" });
}
export const fmtTime = (t?: string | null) => (t ? t.slice(0, 5) : "—");
export function fmtDateTime(ts?: string | null, seconds = false) {
  if (!ts) return "—";
  const d = new Date(ts);
  return `${d.toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" })} ${pad(d.getHours())}:${pad(d.getMinutes())}${seconds ? ":" + pad(d.getSeconds()) : ""}`;
}
export function fmtClock(ts?: string | null) {
  if (!ts) return "—";
  const d = new Date(ts);
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}
export const todayIso = () => { const d = new Date(); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
export const fmtBytes = (n: number) => (n < 1024 * 1024 ? `${Math.max(1, Math.round(n / 1024))} KB` : `${(n / 1024 / 1024).toFixed(1)} MB`);
export const homeFor = (role?: string) =>
  role === "STUDENT" ? "/student" : role === "TEACHER" ? "/teacher" : role === "OFFICE" ? "/office" : role === "ADMIN" ? "/admin" : "/login";
