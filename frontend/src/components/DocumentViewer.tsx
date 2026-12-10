"use client";
import { useEffect, useState } from "react";
import { apiBlob, download } from "@/lib/api";
import { fmtBytes, fmtDateTime } from "@/lib/format";
import type { DocumentInfo } from "@/lib/types";
import { Modal } from "./feedback";
import { Button, Loading } from "./ui";

/** Lists supporting documents; opens PDFs and images in a viewer (fetched with the auth header). */
export function DocumentList({ docs }: { docs: DocumentInfo[] }) {
  const [open, setOpen] = useState<DocumentInfo | null>(null);
  if (!docs.length) return <p className="text-sm text-slate-500">No supporting document uploaded.</p>;
  return (
    <>
      <ul className="divide-y divide-slate-100 rounded-lg border border-slate-200">
        {docs.map((d) => (
          <li key={d.id} className="flex flex-wrap items-center gap-3 px-3 py-2.5">
            <span className="flex h-9 w-9 items-center justify-center rounded bg-slate-100 text-xs font-bold text-slate-500">
              {d.contentType === "application/pdf" ? "PDF" : "IMG"}
            </span>
            <div className="min-w-0 flex-1">
              <div className="truncate text-sm font-medium">{d.originalFilename}</div>
              <div className="text-xs text-slate-500">
                {fmtBytes(d.sizeBytes)} · {d.physicalCopy ? "Scanned paper copy" : "Uploaded"} by {d.uploadedByName} · {fmtDateTime(d.uploadedAt)}
              </div>
            </div>
            <Button size="sm" variant="secondary" onClick={() => setOpen(d)}>View</Button>
            <Button size="sm" variant="ghost" onClick={() => download(`/api/documents/${d.id}`, d.originalFilename)}>Download</Button>
          </li>
        ))}
      </ul>
      {open && <Viewer doc={open} onClose={() => setOpen(null)} />}
    </>
  );
}

function Viewer({ doc, onClose }: { doc: DocumentInfo; onClose: () => void }) {
  const [url, setUrl] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    let u: string | null = null;
    apiBlob(`/api/documents/${doc.id}`).then((b) => { u = URL.createObjectURL(b); setUrl(u); }).catch((e) => setError(e.message));
    return () => { if (u) URL.revokeObjectURL(u); };
  }, [doc.id]);
  return (
    <Modal open onClose={onClose} title={doc.originalFilename} wide>
      {error && <p className="text-red-600">{error}</p>}
      {!url && !error && <Loading />}
      {url && (doc.contentType === "application/pdf"
        ? <iframe src={url} title={doc.originalFilename} className="h-[70vh] w-full rounded border" />
        // eslint-disable-next-line @next/next/no-img-element
        : <img src={url} alt={doc.originalFilename} className="mx-auto max-h-[70vh] rounded" />)}
    </Modal>
  );
}
