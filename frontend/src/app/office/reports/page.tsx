"use client";
import { ReportView } from "@/components/ReportView";
import { PageHeader } from "@/components/ui";

export default function OfficeReports() {
  return (<><PageHeader title="Late attendance reports" subtitle="Untick “Late arrivals only” for the full attendance report." /><ReportView title="Filters" lateOnlyDefault /></>);
}
