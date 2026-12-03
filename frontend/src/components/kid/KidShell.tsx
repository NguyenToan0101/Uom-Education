"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { studentApi } from "@/lib/api";
import { avatar } from "@/lib/constants";
import { clearSession, loadSession, type StudentProfile } from "@/lib/session";
import type { Rewards, UsageToday } from "@/lib/types";

interface Ctx {
  me: StudentProfile;
  rewards: Rewards | null;
  refreshRewards: () => void;
}

const StudentCtx = createContext<Ctx | null>(null);

export function useStudent(): Ctx {
  const c = useContext(StudentCtx);
  if (!c) throw new Error("useStudent ngoài KidShell");
  return c;
}

const NAV = [
  { href: "/hoc-sinh", icon: "🏠", label: "Nhà" },
  { href: "/hoc-sinh/bai-tap", icon: "📒", label: "Bài tập" },
  { href: "/hoc-sinh/luyen-toan", icon: "🧮", label: "Luyện Toán" },
  { href: "/hoc-sinh/luyen-doc", icon: "📖", label: "Luyện đọc" },
  { href: "/hoc-sinh/phan-thuong", icon: "🏆", label: "Phần thưởng" },
];

export default function KidShell({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const path = usePathname();
  const [me, setMe] = useState<StudentProfile | null>(null);
  const [rewards, setRewards] = useState<Rewards | null>(null);
  const [usage, setUsage] = useState<UsageToday | null>(null);
  const [unread, setUnread] = useState(0);

  useEffect(() => {
    const s = loadSession<StudentProfile>("student");
    if (!s) router.replace("/hoc-sinh/dang-nhap");
    else setMe(s.profile);
  }, [router]);

  const refreshRewards = useCallback(() => {
    if (!me) return;
    studentApi.get<Rewards>(`/api/students/${me.id}/rewards`).then(setRewards).catch(() => {});
    studentApi.get<{ unread: number }>("/api/notifications/unread-count").then((r) => setUnread(r.unread)).catch(() => {});
  }, [me]);

  useEffect(() => {
    refreshRewards();
  }, [refreshRewards, path]);

  // Nhịp đếm thời gian dùng: chỉ khi tab đang hiển thị. Server tự tính thời gian giữa hai nhịp.
  useEffect(() => {
    if (!me) return;
    const beat = () => {
      if (document.visibilityState !== "visible") return;
      studentApi.post<UsageToday>("/api/student/usage/heartbeat").then(setUsage).catch(() => {});
    };
    beat();
    const t = window.setInterval(beat, 60_000);
    document.addEventListener("visibilitychange", beat);
    return () => {
      window.clearInterval(t);
      document.removeEventListener("visibilitychange", beat);
    };
  }, [me]);

  if (!me) return <div className="grid min-h-screen place-items-center bg-brand-50 font-kid text-2xl">🌱</div>;

  const logout = () => {
    clearSession("student");
    router.replace("/hoc-sinh/dang-nhap");
  };

  return (
    <StudentCtx.Provider value={{ me, rewards, refreshRewards }}>
      <div className="min-h-screen bg-gradient-to-b from-sky2-100 via-brand-50 to-sun-100 pb-28 font-kid sm:pb-8">
        <header className="sticky top-0 z-20 border-b-4 border-brand-200 bg-white/90 backdrop-blur">
          <div className="mx-auto flex max-w-5xl items-center gap-3 px-4 py-2">
            <Link href="/hoc-sinh" className="flex items-center gap-2">
              <span className="text-4xl">{avatar(me.avatar)}</span>
              <span className="leading-tight">
                <span className="block text-xl font-extrabold">Chào {me.givenName}!</span>
                <span className="block text-sm text-slate-500">Lớp {me.className}</span>
              </span>
            </Link>
            <nav className="ml-4 hidden gap-1 sm:flex">
              {NAV.slice(1).map((n) => (
                <Link key={n.href} href={n.href}
                  className={`rounded-2xl px-3 py-2 text-lg font-bold ${path.startsWith(n.href) ? "bg-brand-100 text-brand-800" : "hover:bg-slate-100"}`}>
                  {n.icon} {n.label}
                </Link>
              ))}
            </nav>
            <div className="ml-auto flex items-center gap-2">
              <span className="rounded-2xl bg-sun-200 px-3 py-1 text-xl font-extrabold" title="Ngôi sao">⭐ {rewards?.totalStars ?? 0}</span>
              <span className="hidden rounded-2xl bg-berry-100 px-3 py-1 text-xl font-extrabold sm:inline" title="Chuỗi ngày học">🔥 {rewards?.currentStreak ?? 0}</span>
              <Link href="/hoc-sinh/thong-bao" className="relative rounded-2xl bg-white px-2 py-1 text-2xl" aria-label="Thông báo">
                🔔{unread > 0 && <span className="absolute -right-1 -top-1 grid h-5 min-w-5 place-items-center rounded-full bg-berry-500 px-1 text-xs text-white">{unread}</span>}
              </Link>
              <button onClick={logout} className="rounded-2xl px-2 py-1 text-2xl hover:bg-slate-100" aria-label="Đăng xuất" title="Đăng xuất">🚪</button>
            </div>
          </div>
          {usage?.limitMinutes != null && !usage.locked && (usage.remainingMinutes ?? 99) <= 5 && (
            <div className="bg-sun-200 py-1 text-center text-lg font-bold">⏰ Còn {usage.remainingMinutes} phút học hôm nay</div>
          )}
        </header>

        <main className="mx-auto max-w-5xl px-4 py-6">{children}</main>

        <nav className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t-4 border-brand-200 bg-white sm:hidden">
          {NAV.map((n) => {
            const active = n.href === "/hoc-sinh" ? path === n.href : path.startsWith(n.href);
            return (
              <Link key={n.href} href={n.href} className={`flex flex-col items-center py-2 text-sm font-bold ${active ? "text-brand-700" : "text-slate-500"}`}>
                <span className={`text-3xl ${active ? "animate-wiggle" : ""}`}>{n.icon}</span>
                {n.label}
              </Link>
            );
          })}
        </nav>

        {usage?.locked && (
          <div className="fixed inset-0 z-50 grid place-items-center bg-sky2-100/95 p-6 text-center">
            <div className="kid-card max-w-md animate-pop">
              <div className="text-7xl">🌙</div>
              <h2 className="mt-2 text-3xl font-extrabold">Hết giờ học hôm nay rồi!</h2>
              <p className="mt-2 text-xl text-slate-600">
                Con đã học {usage.usedMinutes} phút – đủ thời gian bố mẹ cho phép. Đi chơi và nghỉ mắt thôi, mai mình học tiếp nhé!
              </p>
              <button onClick={logout} className="kid-btn-primary mt-6">Tạm biệt 👋</button>
            </div>
          </div>
        )}
      </div>
    </StudentCtx.Provider>
  );
}

export function KidLoading() {
  return <div className="py-20 text-center text-5xl"><span className="inline-block animate-floaty">🌱</span></div>;
}

export function KidError({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="kid-card text-center">
      <div className="text-6xl">🙈</div>
      <p className="mt-2 text-xl">{message}</p>
      {onRetry && <button className="kid-btn-sun mt-4" onClick={onRetry}>Thử lại</button>}
    </div>
  );
}

export function Stars({ n, max = 3, size = "text-4xl" }: { n: number; max?: number; size?: string }) {
  return (
    <span className={size} aria-label={`${n} trên ${max} sao`}>
      {Array.from({ length: max }, (_, i) => (
        <span key={i} className={i < n ? "" : "opacity-20 grayscale"}>⭐</span>
      ))}
    </span>
  );
}

export function Celebrate({ show }: { show: boolean }) {
  if (!show) return null;
  const bits = ["🎉", "⭐", "🌟", "✨", "🎊", "🌱"];
  return (
    <div className="pointer-events-none fixed inset-0 z-40 overflow-hidden" aria-hidden>
      {Array.from({ length: 18 }, (_, i) => (
        <span key={i} className="absolute animate-pop text-4xl"
          style={{ left: `${(i * 53) % 100}%`, top: `${(i * 37) % 80}%`, animationDelay: `${(i % 6) * 60}ms` }}>
          {bits[i % bits.length]}
        </span>
      ))}
    </div>
  );
}
