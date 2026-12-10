"use client";
import { ReportView } from "@/components/ReportView";
import { PageHeader } from "@/components/ui";

export default function AdminReports() {
  return (<><PageHeader title="Attendance reports" /><ReportView title="Filters" /></>);
}
