"use client";
import { useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { qs } from "@/lib/api";
import { useApi } from "@/lib/hooks";
import type { SchoolClass, User } from "@/lib/types";
import { Button, Card, Loading, PageHeader } from "@/components/ui";

/** Printable student ID cards. The QR code holds the card number the scanner reads. */
export default function Cards() {
  const [classId, setClassId] = useState("");
  const classes = useApi<SchoolClass[]>("/api/admin/classes");
  const users = useApi<User[]>(`/api/admin/users${qs({ role: "STUDENT", classId })}`);
  return (
    <>
      <PageHeader title="Student ID cards" subtitle="Print and hand out. A replacement card (Users → New card) makes the old one stop working."
        actions={<><select className="input w-auto" value={classId} onChange={(e) => setClassId(e.target.value)}><option value="">All classes</option>
          {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.code}</option>)}</select><Button onClick={() => window.print()}>Print</Button></>} />
      {users.loading && !users.data ? <Loading /> : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 print:grid-cols-2">
          {users.data?.filter((u) => u.cardActive).map((u) => (
            <Card key={u.id} className="break-inside-avoid">
              <div className="flex items-center gap-4">
                <QRCodeSVG value={u.cardUid || ""} size={110} level="M" />
                <div className="min-w-0">
                  <div className="text-xs font-bold uppercase tracking-wider text-brand-600">Student ID card</div>
                  <div className="text-lg font-bold leading-tight">{u.fullName}</div>
                  <div className="text-sm">{u.studentNumber}</div>
                  <div className="text-sm text-slate-500">{u.classCode}</div>
                  <div className="mt-1 font-mono text-xs text-slate-500">{u.cardUid}</div>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}
    </>
  );
}
