"use client";

import AdultShell from "@/components/adult/AdultShell";

const NAV = [{ href: "/phu-huynh", label: "Con của tôi", icon: "👨‍👩‍👧", exact: true }];
const ROLES = ["PARENT"];

export default function ParentLayout({ children }: { children: React.ReactNode }) {
  return <AdultShell title="Phụ huynh" accent="bg-sky-100 text-sky-800" nav={NAV} requireAny={ROLES}>{children}</AdultShell>;
}
