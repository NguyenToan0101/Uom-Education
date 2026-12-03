"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { createContext, useContext, useEffect, useState } from "react";
import { adultApi } from "@/lib/api";
import { ROLE_LABELS } from "@/lib/constants";
import { clearSession, loadSession, type AdultProfile } from "@/lib/session";

export interface NavItem { href: string; label: string; icon: string; exact?: boolean }

const AdultCtx = createContext<AdultProfile | null>(null);
export const useAdult = () => {
  const c = useContext(AdultCtx);
  if (!c) throw new Error("useAdult ngoài AdultShell");
  return c;
};

/**
 * Khung giao diện người lớn: thanh bên, gọn, nhiều thông tin – khác hẳn giao diện học sinh.
 * `requireAny`: vai trò được vào khu này (giáo viên / phụ huynh / quản trị).
 */
export default function AdultShell({ title, accent, nav, requireAny, children }: {
  title: string; accent: string; nav: NavItem[]; requireAny: string[]; children: React.ReactNode;
}) {
  const router = useRouter();
  const path = usePathname();
  const [me, setMe] = useState<AdultProfile | null>(null);
  const [denied, setDenied] = useState(false);
  const [open, setOpen] = useState(false);
  const [unread, setUnread] = useState(0);

  useEffect(() => {
    const s = loadSession<AdultProfile>("adult");
    if (!s) {
      router.replace("/dang-nhap");
      return;
    }
    if (!s.profile.roles.some((r) => requireAny.includes(r))) setDenied(true);
    setMe(s.profile);
  }, [router, requireAny]);

  useEffect(() => {
    if (!me) return;
    adultApi.get<{ unread: number }>("/api/notifications/unread-count").then((r) => setUnread(r.unread)).catch(() => {});
  }, [me, path]);

  useEffect(() => setOpen(false), [path]);

  if (!me) return <div className="grid min-h-screen place-items-center font-adult text-slate-400">Đang tải…</div>;
  if (denied) {
    return (
      <div className="grid min-h-screen place-items-center bg-slate-50 font-adult">
        <div className="card max-w-sm p-6 text-center">
          <p className="font-semibold">Tài khoản của bạn không có quyền vào khu vực này.</p>
          <div className="mt-4 flex justify-center gap-2">
            <Link href="/dang-nhap" className="btn-secondary" onClick={() => clearSession("adult")}>Đổi tài khoản</Link>
          </div>
        </div>
      </div>
    );
  }

  const areas = [
    { roles: ["TEACHER", "HEAD_TEACHER"], href: "/giao-vien", label: "Giáo viên" },
    { roles: ["PARENT"], href: "/phu-huynh", label: "Phụ huynh" },
    { roles: ["SCHOOL_ADMIN", "SYSTEM_ADMIN"], href: "/quan-tri", label: "Quản trị" },
  ].filter((a) => a.roles.some((r) => me.roles.includes(r)));

  const isActive = (n: NavItem) => (n.exact ? path === n.href : path === n.href || path.startsWith(n.href + "/"));

  const sidebar = (
    <aside className="flex h-full w-64 flex-col border-r border-slate-200 bg-white">
      <div className="flex items-center gap-2 px-5 py-4">
        <span className="text-2xl">🌱</span>
        <span className="text-lg font-bold">Ươm</span>
        <span className={`chip ml-auto ${accent}`}>{title}</span>
      </div>
      <nav className="flex-1 space-y-0.5 px-3">
        {nav.map((n) => (
          <Link key={n.href} href={n.href}
            className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${isActive(n) ? "bg-brand-50 text-brand-800" : "text-slate-600 hover:bg-slate-50"}`}>
            <span className="w-5 text-center">{n.icon}</span>{n.label}
          </Link>
        ))}
      </nav>
      {areas.length > 1 && (
        <div className="border-t border-slate-100 px-3 py-3">
          <p className="px-3 pb-1 text-xs font-semibold uppercase text-slate-400">Chuyển khu vực</p>
          {areas.map((a) => (
            <Link key={a.href} href={a.href} className="block rounded-lg px-3 py-1.5 text-sm text-slate-600 hover:bg-slate-50">{a.label}</Link>
          ))}
        </div>
      )}
      <div className="border-t border-slate-100 p-4 text-sm">
        <p className="font-semibold">{me.displayName}</p>
        <p className="text-xs text-slate-500">{me.roles.map((r) => ROLE_LABELS[r] ?? r).join(" · ")}</p>
        <div className="mt-2 flex gap-3 text-xs">
          <Link href="/tai-khoan" className="text-brand-700 hover:underline">Tài khoản</Link>
          <button className="text-slate-500 hover:underline" onClick={() => { clearSession("adult"); router.replace("/dang-nhap"); }}>Đăng xuất</button>
        </div>
      </div>
    </aside>
  );

  return (
    <AdultCtx.Provider value={me}>
      <div className="flex min-h-screen bg-slate-50 font-adult text-slate-800">
        <div className="no-print sticky top-0 hidden h-screen lg:block">{sidebar}</div>
        {open && (
          <div className="no-print fixed inset-0 z-40 lg:hidden" onClick={() => setOpen(false)}>
            <div className="absolute inset-0 bg-black/30" />
            <div className="relative h-full w-64" onClick={(e) => e.stopPropagation()}>{sidebar}</div>
          </div>
        )}
        <div className="min-w-0 flex-1">
          <header className="no-print sticky top-0 z-30 flex items-center gap-3 border-b border-slate-200 bg-white/90 px-4 py-2.5 backdrop-blur lg:px-8">
            <button className="btn-ghost lg:hidden" onClick={() => setOpen(true)} aria-label="Mở menu">☰</button>
            <span className="font-semibold lg:hidden">🌱 Ươm</span>
            <Link href={`${(areas.find((a) => path.startsWith(a.href)) ?? areas[0])?.href ?? ""}/thong-bao`} className="btn-ghost relative ml-auto" aria-label="Thông báo">
              🔔{unread > 0 && <span className="absolute right-1 top-0.5 grid h-4 min-w-4 place-items-center rounded-full bg-red-500 px-1 text-[10px] text-white">{unread}</span>}
            </Link>
          </header>
          <main className="mx-auto max-w-7xl p-4 lg:p-8">{children}</main>
        </div>
      </div>
    </AdultCtx.Provider>
  );
}

export function PageHeader({ title, subtitle, actions, back }: { title: string; subtitle?: React.ReactNode; actions?: React.ReactNode; back?: { href: string; label: string } }) {
  return (
    <div className="mb-6">
      {back && <Link href={back.href} className="no-print mb-1 inline-block text-sm text-slate-500 hover:text-brand-700">← {back.label}</Link>}
      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-0 flex-1">
          <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
          {subtitle && <p className="mt-0.5 text-sm text-slate-500">{subtitle}</p>}
        </div>
        {actions && <div className="no-print flex flex-wrap gap-2">{actions}</div>}
      </div>
    </div>
  );
}

export function Loading() {
  return <div className="py-16 text-center text-sm text-slate-400">Đang tải…</div>;
}

export function ErrorBox({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
      {message} {onRetry && <button className="ml-2 underline" onClick={onRetry}>Thử lại</button>}
    </div>
  );
}

export function Empty({ children }: { children: React.ReactNode }) {
  return <div className="rounded-xl border border-dashed border-slate-300 p-8 text-center text-sm text-slate-500">{children}</div>;
}

export function Stat({ label, value, hint, tone = "" }: { label: string; value: React.ReactNode; hint?: string; tone?: string }) {
  return (
    <div className="card p-4">
      <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-1 text-2xl font-bold ${tone}`}>{value}</p>
      {hint && <p className="text-xs text-slate-500">{hint}</p>}
    </div>
  );
}

export function Modal({ title, onClose, children, wide }: { title: string; onClose: () => void; children: React.ReactNode; wide?: boolean }) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [onClose]);
  return (
    <div className="no-print fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-black/40 p-4 pt-16" onClick={onClose}>
      <div role="dialog" aria-modal className={`card w-full ${wide ? "max-w-4xl" : "max-w-lg"} p-5`} onClick={(e) => e.stopPropagation()}>
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold">{title}</h2>
          <button className="btn-ghost" onClick={onClose} aria-label="Đóng">✕</button>
        </div>
        {children}
      </div>
    </div>
  );
}

export function Notifications() {
  const [items, setItems] = useState<{ id: string; type: string; title: string; body: string; link: string | null; read: boolean; createdAt: string }[] | null>(null);
  const load = () => adultApi.get<typeof items>("/api/notifications").then(setItems).catch(() => setItems([]));
  useEffect(() => { void load(); }, []);
  if (!items) return <Loading />;
  return (
    <div>
      <PageHeader title="Thông báo" />
      {items.length === 0 ? <Empty>Chưa có thông báo.</Empty> : (
        <div className="card divide-y divide-slate-100">
          {items.map((n) => (
            <button key={n.id} className={`block w-full px-4 py-3 text-left hover:bg-slate-50 ${n.read ? "" : "bg-brand-50/50"}`}
              onClick={async () => {
                if (!n.read) await adultApi.post(`/api/notifications/${n.id}/read`).catch(() => {});
                if (n.link && !n.link.startsWith("/hoc-sinh")) window.location.href = n.link;
                else void load();
              }}>
              <p className="text-sm font-semibold">{!n.read && <span className="mr-1 inline-block h-2 w-2 rounded-full bg-brand-500" />}{n.title}</p>
              <p className="text-sm text-slate-600">{n.body}</p>
              <p className="text-xs text-slate-400">{new Date(n.createdAt).toLocaleString("vi-VN")}</p>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
