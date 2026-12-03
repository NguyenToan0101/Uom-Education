"use client";

import Link from "next/link";
import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { fmtRelative } from "@/lib/format";
import type { NotificationView } from "@/lib/types";
import { KidLoading, useStudent } from "@/components/kid/KidShell";

const ICON: Record<string, string> = { HOMEWORK_ASSIGNED: "📒", HOMEWORK_REMINDER: "⏰", HOMEWORK_GRADED: "✅", BADGE_AWARDED: "🏅" };

export default function KidNotifications() {
  const { refreshRewards } = useStudent();
  const { data, loading, reload } = useLoad(() => studentApi.get<NotificationView[]>("/api/notifications"));
  const read = async (n: NotificationView) => {
    if (!n.read) await studentApi.post(`/api/notifications/${n.id}/read`).catch(() => {});
    refreshRewards();
    reload();
  };
  if (loading) return <KidLoading />;
  return (
    <div className="mx-auto max-w-3xl space-y-4">
      <h1 className="text-3xl font-extrabold">🔔 Thông báo</h1>
      {(data ?? []).length === 0 && <div className="kid-card text-center text-xl">Chưa có thông báo nào.</div>}
      {(data ?? []).map((n) => {
        const inner = (
          <div className={`kid-card flex gap-4 ${n.read ? "opacity-70" : "ring-4 ring-sun-300"}`}>
            <span className="text-4xl">{ICON[n.type] ?? "💌"}</span>
            <span className="flex-1">
              <span className="block text-xl font-extrabold">{n.title}</span>
              <span className="block text-lg">{n.body}</span>
              <span className="block text-sm text-slate-500">{fmtRelative(n.createdAt)}</span>
            </span>
          </div>
        );
        const href = n.link?.startsWith("/hoc-sinh") ? n.link : null;
        return href ? <Link key={n.id} href={href} onClick={() => void read(n)}>{inner}</Link>
          : <button key={n.id} className="block w-full text-left" onClick={() => void read(n)}>{inner}</button>;
      })}
    </div>
  );
}
