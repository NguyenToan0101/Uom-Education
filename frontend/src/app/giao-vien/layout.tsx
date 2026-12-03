"use client";

import AdultShell from "@/components/adult/AdultShell";

const NAV = [
  { href: "/giao-vien", label: "Tổng quan", icon: "🏠", exact: true },
  { href: "/giao-vien/bai-tap", label: "Bài tập về nhà", icon: "📒" },
  { href: "/giao-vien/ngan-hang", label: "Ngân hàng câu hỏi", icon: "🗂️" },
  { href: "/giao-vien/luyen-doc", label: "Luyện đọc", icon: "🎙️" },
];
const ROLES = ["TEACHER", "HEAD_TEACHER"];

export default function TeacherLayout({ children }: { children: React.ReactNode }) {
  return <AdultShell title="Giáo viên" accent="bg-brand-100 text-brand-800" nav={NAV} requireAny={ROLES}>{children}</AdultShell>;
}
