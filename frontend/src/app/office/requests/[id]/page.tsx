"use client";
import { useParams } from "next/navigation";
import { RequestDetail } from "@/components/RequestDetail";

export default function OfficeRequest() {
  const id = Number(useParams<{ id: string }>().id);
  return <RequestDetail id={id} backHref="/office/requests" canDecide canAttachScan />;
}
