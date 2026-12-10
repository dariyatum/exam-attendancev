import type { Metadata, Viewport } from "next";
import "./globals.css";
import { AuthProvider } from "@/lib/auth";
import { FeedbackProvider } from "@/components/feedback";

export const metadata: Metadata = {
  title: "ExamAttend — Examination Attendance",
  description: "Examination attendance by student ID card scanning",
};
export const viewport: Viewport = { width: "device-width", initialScale: 1, themeColor: "#4f46e5" };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body className="antialiased">
        <AuthProvider><FeedbackProvider>{children}</FeedbackProvider></AuthProvider>
      </body>
    </html>
  );
}
