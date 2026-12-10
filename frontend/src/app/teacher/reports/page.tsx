"use client";
import { ReportView } from "@/components/ReportView";
import { PageHeader } from "@/components/ui";

export default function TeacherReports() {
  return (<><PageHeader title="Attendance reports" subtitle="Covers the examination sessions you supervise." /><ReportView title="Filters" /></>);
}
