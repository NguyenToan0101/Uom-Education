"use client";

import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import AdultShell, { PageHeader } from "@/components/adult/AdultShell";

const ALL = ["TEACHER", "HEAD_TEACHER", "PARENT", "SCHOOL_ADMIN", "SYSTEM_ADMIN"];

export default function Account() {
  return (
    <AdultShell title="Tài khoản" accent="bg-slate-100 text-slate-700" requireAny={ALL}
      nav={[{ href: "/tai-khoan", label: "Đổi mật khẩu", icon: "🔑", exact: true }]}>
      <ChangePassword />
    </AdultShell>
  );
}

function ChangePassword() {
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [again, setAgain] = useState("");
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  return (
    <div className="max-w-md">
      <PageHeader title="Đổi mật khẩu" />
      <form className="card space-y-3 p-5" onSubmit={async (e) => {
        e.preventDefault();
        if (next !== again) { setMsg({ ok: false, text: "Hai lần nhập mật khẩu mới không khớp." }); return; }
        try { await adultApi.post("/api/me/password", { currentPassword: current, newPassword: next }); setMsg({ ok: true, text: "Đã đổi mật khẩu." }); setCurrent(""); setNext(""); setAgain(""); }
        catch (x) { setMsg({ ok: false, text: errorMessage(x) }); }
      }}>
        <div><label className="label">Mật khẩu hiện tại</label><input type="password" className="input" required value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" /></div>
        <div><label className="label">Mật khẩu mới (ít nhất 8 ký tự)</label><input type="password" className="input" required minLength={8} value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" /></div>
        <div><label className="label">Nhập lại mật khẩu mới</label><input type="password" className="input" required value={again} onChange={(e) => setAgain(e.target.value)} autoComplete="new-password" /></div>
        {msg && <p className={`text-sm ${msg.ok ? "text-brand-700" : "text-red-600"}`}>{msg.text}</p>}
        <button className="btn-primary">Lưu</button>
      </form>
    </div>
  );
}
