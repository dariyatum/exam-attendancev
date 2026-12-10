"use client";
import { useEffect, useId, useRef, useState } from "react";

/**
 * Camera scanner for the student ID card (QR code or common 1D barcodes).
 * Calls onResult once with the decoded text, then stops the camera.
 */
export default function QrScanner({ onResult }: { onResult: (text: string) => void }) {
  const id = "qr-" + useId().replace(/:/g, "");
  const [error, setError] = useState<string | null>(null);
  const done = useRef(false);
  const cb = useRef(onResult);
  cb.current = onResult;

  useEffect(() => {
    if (!window.isSecureContext) {
      setError("The camera only works on a secure (https) address or on localhost. Type your card number below instead.");
      return;
    }
    let cancelled = false;
    let stop: () => Promise<void> = async () => {};
    (async () => {
      const { Html5Qrcode, Html5QrcodeSupportedFormats: F } = await import("html5-qrcode");
      if (cancelled) return;
      const scanner = new Html5Qrcode(id, {
        verbose: false,
        formatsToSupport: [F.QR_CODE, F.CODE_128, F.CODE_39, F.EAN_13, F.DATA_MATRIX, F.PDF_417],
      });
      const started = scanner.start(
        { facingMode: "environment" },
        { fps: 10, qrbox: (w, h) => { const s = Math.floor(Math.min(w, h) * 0.75); return { width: s, height: s }; } },
        (text) => {
          if (done.current) return;
          done.current = true;
          navigator.vibrate?.(80);
          stop().finally(() => cb.current(text.trim()));
        },
        () => {},
      );
      stop = async () => { try { await started; if (scanner.isScanning) await scanner.stop(); scanner.clear(); } catch { /* already stopped */ } };
      started.catch((e: unknown) => {
        const msg = String((e as Error)?.message || e);
        setError(/permission|NotAllowed/i.test(msg)
          ? "Camera permission was refused. Allow camera access in your browser settings, or type your card number below."
          : "Could not start the camera. Type your card number below instead.");
      });
    })();
    return () => { cancelled = true; stop(); };
  }, [id]);

  return (
    <div>
      {error ? (
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">{error}</div>
      ) : (
        <div className="overflow-hidden rounded-xl bg-slate-900">
          <div id={id} className="w-full [&_video]:!w-full" />
        </div>
      )}
    </div>
  );
}
