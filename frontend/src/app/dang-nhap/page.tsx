"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { errorMessage, publicApi } from "@/lib/api";
import { homeForRoles, loadSession, saveSession, type AdultProfile } from "@/lib/session";

interface LoginResponse { accessToken: string; expiresAt: string; user: AdultProfile }

export default function AdultLogin() {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const s = loadSession<AdultProfile>("adult");
    if (s) router.replace(homeForRoles(s.profile.roles));
  }, [router]);

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const res = await publicApi.post<LoginResponse>("/api/auth/login", { email, password });
      saveSession("adult", { accessToken: res.accessToken, expiresAt: res.expiresAt, profile: res.user });
      router.replace(homeForRoles(res.user.roles));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid min-h-screen bg-slate-50 font-adult md:grid-cols-2">
      <div className="hidden flex-col justify-between bg-brand-700 p-10 text-white md:flex">
        <Link href="/" className="text-2xl font-bold">🌱 Ươm</Link>
        <div>
          <h1 className="text-3xl font-bold leading-snug">Dành cho thầy cô, phụ huynh và nhà trường</h1>
          <ul className="mt-6 space-y-2 text-brand-100">
            <li>✓ Giao bài tập, tự chấm trắc nghiệm, AI gợi ý điểm tự luận</li>
            <li>✓ Bản đồ kỹ năng của cả lớp theo CT GDPT 2018</li>
            <li>✓ Báo cáo tuần gửi phụ huynh</li>
          </ul>
        </div>
        <p className="text-sm text-brand-200">Học sinh? <Link href="/hoc-sinh/dang-nhap" className="underline">Vào trang của con</Link></p>
      </div>
      <div className="flex items-center justify-center p-6">
        <form onSubmit={submit} className="card w-full max-w-sm space-y-4 p-6">
          <div>
            <h2 className="text-xl font-bold">Đăng nhập</h2>
            <p className="text-sm text-slate-500">Dùng email nhà trường cấp hoặc email phụ huynh đã đăng ký.</p>
          </div>
          <div>
            <label className="label" htmlFor="email">Email</label>
            <input id="email" type="email" className="input" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="username" />
          </div>
          <div>
            <label className="label" htmlFor="pw">Mật khẩu</label>
            <input id="pw" type="password" className="input" value={password} onChange={(e) => setPassword(e.target.value)} required autoComplete="current-password" />
          </div>
          {error && <p className="rounded-lg bg-red-50 p-2 text-sm text-red-700">{error}</p>}
          <button className="btn-primary w-full" disabled={busy}>{busy ? "Đang đăng nhập…" : "Đăng nhập"}</button>
          {process.env.NODE_ENV !== "production" && (
            <div className="rounded-lg bg-slate-50 p-3 text-xs text-slate-500">
              <b>Tài khoản demo</b> (mật khẩu <code>matkhau123</code>):
              {[["co.lan@demo.uom.vn", "Giáo viên"], ["phuhuynh@demo.uom.vn", "Phụ huynh"], ["admin@demo.uom.vn", "Quản trị trường"], ["sysadmin@demo.uom.vn", "Quản trị hệ thống"]].map(([e, r]) => (
                <button key={e} type="button" className="block hover:text-brand-700" onClick={() => { setEmail(e); setPassword("matkhau123"); }}>• {r}: {e}</button>
              ))}
            </div>
          )}
        </form>
      </div>
    </div>
  );
}
