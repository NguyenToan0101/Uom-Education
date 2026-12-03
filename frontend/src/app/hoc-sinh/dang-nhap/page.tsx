"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { errorMessage, publicApi } from "@/lib/api";
import { ANIMALS, avatar } from "@/lib/constants";
import { saveSession, type StudentProfile } from "@/lib/session";

interface Roster { className: string; gradeLevel: number; students: { studentId: string; givenName: string; avatar: string }[] }
interface LoginResponse { accessToken: string; expiresAt: string; student: StudentProfile }

const CODE_KEY = "uom.lastClassCode";

export default function StudentLogin() {
  const router = useRouter();
  const [code, setCode] = useState("");
  const [roster, setRoster] = useState<Roster | null>(null);
  const [picked, setPicked] = useState<Roster["students"][number] | null>(null);
  const [animals, setAnimals] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  // Máy tính bảng của lớp: nhớ mã lớp lần trước để các bạn sau chỉ cần chọn tên.
  useEffect(() => {
    const last = window.localStorage.getItem(CODE_KEY);
    if (last) {
      setCode(last);
      void loadRoster(last);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function loadRoster(c: string) {
    setError(null);
    setBusy(true);
    try {
      const r = await publicApi.get<Roster>(`/api/auth/classes/${encodeURIComponent(c.trim())}/roster`);
      setRoster(r);
      window.localStorage.setItem(CODE_KEY, c.trim().toUpperCase());
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  async function choose(animal: string) {
    if (busy || !picked || animals.includes(animal)) return;
    const next = [...animals, animal];
    setAnimals(next);
    if (next.length < 2) return;
    setBusy(true);
    setError(null);
    try {
      const res = await publicApi.post<LoginResponse>("/api/auth/student/picture-login",
        { classCode: code, studentId: picked.studentId, animals: next });
      saveSession("student", { accessToken: res.accessToken, expiresAt: res.expiresAt, profile: res.student });
      router.replace("/hoc-sinh");
    } catch (e) {
      setError(errorMessage(e));
      setAnimals([]);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="min-h-screen bg-gradient-to-b from-sky2-100 to-brand-50 px-4 py-8 font-kid">
      <div className="mx-auto max-w-3xl">
        <div className="mb-6 flex items-center justify-between">
          <Link href="/" className="text-3xl font-extrabold text-brand-700">🌱 Ươm</Link>
          {roster && (
            <button className="kid-btn-ghost min-h-[44px] text-base" onClick={() => {
              setRoster(null); setPicked(null); setAnimals([]); window.localStorage.removeItem(CODE_KEY);
            }}>Đổi lớp</button>
          )}
        </div>

        {!roster && (
          <form className="kid-card mx-auto max-w-md text-center" onSubmit={(e) => { e.preventDefault(); void loadRoster(code); }}>
            <div className="text-6xl">🏫</div>
            <h1 className="mt-2 text-3xl font-extrabold">Mã lớp của con là gì?</h1>
            <input value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} maxLength={8} autoFocus
              aria-label="Mã lớp"
              className="mt-4 w-full rounded-3xl border-4 border-brand-200 bg-white py-3 text-center text-4xl font-extrabold tracking-[0.3em] outline-none focus:border-brand-500" />
            <button className="kid-btn-primary mt-4 w-full" disabled={busy || code.trim().length < 6}>Vào lớp ➜</button>
            <p className="mt-4 text-lg text-slate-500">Hoặc quét thẻ đăng nhập thầy cô phát cho con 📷</p>
          </form>
        )}

        {roster && !picked && (
          <div>
            <h1 className="mb-4 text-center text-3xl font-extrabold">Lớp {roster.className} – Con là bạn nào?</h1>
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4">
              {roster.students.map((s) => (
                <button key={s.studentId} onClick={() => setPicked(s)}
                  className="kid-card flex flex-col items-center gap-1 transition hover:-translate-y-1 hover:bg-brand-50 active:translate-y-0">
                  <span className="text-6xl">{avatar(s.avatar)}</span>
                  <span className="text-2xl font-extrabold">{s.givenName}</span>
                </button>
              ))}
            </div>
          </div>
        )}

        {roster && picked && (
          <div className="kid-card mx-auto max-w-2xl text-center">
            <button className="float-left text-lg text-slate-500" onClick={() => { setPicked(null); setAnimals([]); setError(null); }}>← Quay lại</button>
            <div className="text-6xl">{avatar(picked.avatar)}</div>
            <h1 className="text-3xl font-extrabold">Chào {picked.givenName}!</h1>
            <p className="mt-1 text-xl text-slate-600">Chọn <b>2 con vật</b> bí mật của con, theo đúng thứ tự nhé.</p>
            <div className="my-4 flex justify-center gap-4">
              {[0, 1].map((i) => (
                <span key={i} className="grid h-20 w-20 place-items-center rounded-3xl border-4 border-dashed border-brand-300 bg-brand-50 text-5xl">
                  {animals[i] ? ANIMALS[animals[i]].emoji : i + 1}
                </span>
              ))}
            </div>
            <div className="grid grid-cols-3 gap-3 sm:grid-cols-4">
              {Object.entries(ANIMALS).map(([k, a]) => (
                <button key={k} onClick={() => void choose(k)} disabled={busy || animals.includes(k)}
                  className="flex flex-col items-center rounded-3xl border-4 border-slate-100 bg-white py-2 shadow-pop transition active:translate-y-1 active:shadow-none disabled:opacity-40">
                  <span className="text-5xl">{a.emoji}</span>
                  <span className="text-lg font-bold">{a.label}</span>
                </button>
              ))}
            </div>
            {animals.length > 0 && !busy && (
              <button className="mt-3 text-lg text-slate-500 underline" onClick={() => setAnimals([])}>Chọn lại</button>
            )}
          </div>
        )}

        {error && <p className="mx-auto mt-4 max-w-md animate-pop rounded-3xl bg-berry-100 p-4 text-center text-xl font-bold text-berry-500">{error}</p>}
      </div>
    </div>
  );
}
