"use client";

import AdultShell from "@/components/adult/AdultShell";

const NAV = [
  { href: "/quan-tri", label: "Lớp & giáo viên", icon: "🏫", exact: true },
  { href: "/quan-tri/noi-dung", label: "Nội dung chương trình", icon: "📚" },
];
const ROLES = ["SCHOOL_ADMIN", "SYSTEM_ADMIN"];

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  return <AdultShell title="Quản trị" accent="bg-violet-100 text-violet-800" nav={NAV} requireAny={ROLES}>{children}</AdultShell>;
}
