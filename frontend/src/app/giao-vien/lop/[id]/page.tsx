"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { ANIMALS, AVATARS, avatar } from "@/lib/constants";
import type { ClassSummary } from "@/lib/types";
import { ErrorBox, Loading, Modal, PageHeader } from "@/components/adult/AdultShell";
import ClassReport from "@/components/adult/ClassReport";
import ReadingAttemptList from "@/components/adult/ReadingAttemptList";
import HomeworkTable from "@/components/adult/HomeworkTable";

interface StudentDetail { id: string; givenName: string; fullName: string; avatar: string; pictureAnimals: string[] }

const TABS = [
  ["bao-cao", "Báo cáo"], ["hoc-sinh", "Học sinh"], ["bai-tap", "Bài tập"], ["luyen-doc", "Luyện đọc"],
] as const;

export default function ClassPage() {
  const { id } = useParams<{ id: string }>();
  const [tab, setTab] = useState<(typeof TABS)[number][0]>("bao-cao");
  const cls = useLoad(() => adultApi.get<ClassSummary>(`/api/classes/${id}`), [id]);
  if (cls.loading) return <Loading />;
  if (cls.error || !cls.data) return <ErrorBox message={cls.error ?? ""} />;
  const c = cls.data;

  return (
    <div>
      <PageHeader title={`Lớp ${c.name}`} back={{ href: "/giao-vien", label: "Tổng quan" }}
        subtitle={<>Khối {c.gradeLevel} · {c.schoolYear} · {c.studentCount} học sinh · Mã lớp <b className="font-mono">{c.classCode}</b></>}
        actions={<>
          <Link href={`/giao-vien/lop/${id}/the-dang-nhap`} className="btn-secondary">🖨️ In thẻ đăng nhập</Link>
          <Link href={`/giao-vien/bai-tap/moi?classId=${id}`} className="btn-primary">+ Giao bài</Link>
        </>} />
      <div className="mb-6 flex gap-1 border-b border-slate-200">
        {TABS.map(([k, l]) => (
          <button key={k} onClick={() => setTab(k)}
            className={`-mb-px border-b-2 px-4 py-2 text-sm font-medium ${tab === k ? "border-brand-600 text-brand-700" : "border-transparent text-slate-500 hover:text-slate-800"}`}>{l}</button>
        ))}
      </div>
      {tab === "bao-cao" && <ClassReport classId={id} studentHref={(s) => `/giao-vien/hoc-sinh/${s}`} />}
      {tab === "hoc-sinh" && <Students classId={id} />}
      {tab === "bai-tap" && <HomeworkTable classId={id} />}
      {tab === "luyen-doc" && <ReadingAttemptList path={`/api/reading/classes/${id}/attempts`} />}
    </div>
  );
}

function Students({ classId }: { classId: string }) {
  const { data, error, loading, reload, setData } = useLoad(() => adultApi.get<StudentDetail[]>(`/api/classes/${classId}/students`), [classId]);
  const [adding, setAdding] = useState(false);
  const [parentFor, setParentFor] = useState<StudentDetail | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [showPw, setShowPw] = useState(false);

  async function reset(s: StudentDetail) {
    if (!confirm(`Đặt lại mật khẩu hình cho ${s.givenName}? Mật khẩu cũ sẽ không dùng được nữa.`)) return;
    try {
      const u = await adultApi.post<StudentDetail>(`/api/classes/${classId}/students/${s.id}/picture-password/reset`);
      setData((data ?? []).map((x) => (x.id === u.id ? u : x)));
      setShowPw(true);
      setMsg(`Mật khẩu mới của ${s.givenName}: ${u.pictureAnimals.map((a) => ANIMALS[a]?.label ?? a).join(" → ")}`);
    } catch (e) { setMsg(errorMessage(e)); }
  }
  async function unlock(s: StudentDetail) {
    try {
      await adultApi.post(`/api/classes/${classId}/students/${s.id}/unlock`);
      setMsg(`Đã mở khoá đăng nhập cho ${s.givenName}.`);
    } catch (e) { setMsg(errorMessage(e)); }
  }

  if (loading) return <Loading />;
  if (error) return <ErrorBox message={error} onRetry={reload} />;
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2">
        <button className="btn-primary" onClick={() => setAdding(true)}>+ Thêm học sinh</button>
        <label className="ml-auto flex items-center gap-2 text-sm text-slate-600">
          <input type="checkbox" checked={showPw} onChange={(e) => setShowPw(e.target.checked)} /> Hiện mật khẩu hình
        </label>
      </div>
      {msg && <p className="rounded-lg bg-brand-50 p-3 text-sm text-brand-800">{msg} <button className="ml-2 underline" onClick={() => setMsg(null)}>Đóng</button></p>}
      <div className="card overflow-x-auto">
        <table className="w-full min-w-[640px]">
          <thead className="bg-slate-50"><tr><th className="th">Học sinh</th><th className="th">Họ tên</th><th className="th">Mật khẩu hình</th><th className="th text-right">Thao tác</th></tr></thead>
          <tbody className="divide-y divide-slate-100">
            {(data ?? []).map((s) => (
              <tr key={s.id}>
                <td className="td"><Link href={`/giao-vien/hoc-sinh/${s.id}`} className="font-medium text-brand-700 hover:underline">{avatar(s.avatar)} {s.givenName}</Link></td>
                <td className="td">{s.fullName}</td>
                <td className="td text-xl">{showPw ? s.pictureAnimals.map((a) => ANIMALS[a]?.emoji ?? a).join(" → ") : "•• → ••"}</td>
                <td className="td space-x-1 text-right">
                  <button className="btn-ghost" onClick={() => void reset(s)}>Đặt lại mật khẩu</button>
                  <button className="btn-ghost" onClick={() => void unlock(s)}>Mở khoá</button>
                  <button className="btn-ghost" onClick={() => setParentFor(s)}>Liên kết phụ huynh</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {adding && <AddStudent classId={classId} onClose={() => setAdding(false)} onDone={(s) => { setAdding(false); setShowPw(true); setData([...(data ?? []), s]); setMsg(`Đã thêm ${s.givenName}. Mật khẩu hình: ${s.pictureAnimals.map((a) => ANIMALS[a]?.label ?? a).join(" → ")}`); }} />}
      {parentFor && <LinkParent classId={classId} student={parentFor} onClose={() => setParentFor(null)} />}
    </div>
  );
}

function AddStudent({ classId, onClose, onDone }: { classId: string; onClose: () => void; onDone: (s: StudentDetail) => void }) {
  const [fullName, setFullName] = useState("");
  const [givenName, setGivenName] = useState("");
  const [av, setAv] = useState("sun");
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  return (
    <Modal title="Thêm học sinh" onClose={onClose}>
      <form className="space-y-3" onSubmit={async (e) => {
        e.preventDefault(); setBusy(true); setErr(null);
        try { onDone(await adultApi.post<StudentDetail>(`/api/classes/${classId}/students`, { fullName, givenName, avatar: av })); }
        catch (x) { setErr(errorMessage(x)); } finally { setBusy(false); }
      }}>
        <div><label className="label">Họ và tên</label><input className="input" value={fullName} required maxLength={120}
          onChange={(e) => { setFullName(e.target.value); const parts = e.target.value.trim().split(/\s+/); setGivenName(parts[parts.length - 1] ?? ""); }} /></div>
        <div><label className="label">Tên gọi (hiện trên màn hình chọn tên)</label><input className="input" value={givenName} required maxLength={60} onChange={(e) => setGivenName(e.target.value)} /></div>
        <div><label className="label">Hình đại diện</label>
          <div className="flex flex-wrap gap-1">{Object.entries(AVATARS).map(([k, v]) => (
            <button type="button" key={k} onClick={() => setAv(k)} className={`h-10 w-10 rounded-lg text-xl ${av === k ? "bg-brand-100 ring-2 ring-brand-500" : "bg-slate-50"}`}>{v}</button>
          ))}</div>
        </div>
        <p className="text-xs text-slate-500">Hệ thống tự tạo mật khẩu hình (2 con vật). Học sinh dưới 16 tuổi: cần phụ huynh xác nhận đồng ý trước khi dùng tính năng giọng nói và AI.</p>
        {err && <p className="text-sm text-red-600">{err}</p>}
        <div className="flex justify-end gap-2"><button type="button" className="btn-secondary" onClick={onClose}>Huỷ</button><button className="btn-primary" disabled={busy}>Thêm</button></div>
      </form>
    </Modal>
  );
}

function LinkParent({ classId, student, onClose }: { classId: string; student: StudentDetail; onClose: () => void }) {
  const [email, setEmail] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [res, setRes] = useState<{ email: string; displayName: string; temporaryPassword: string | null } | null>(null);
  const [err, setErr] = useState<string | null>(null);
  return (
    <Modal title={`Liên kết phụ huynh cho ${student.givenName}`} onClose={onClose}>
      {res ? (
        <div className="space-y-3 text-sm">
          <p>Đã liên kết <b>{res.displayName}</b> ({res.email}).</p>
          {res.temporaryPassword ? (
            <div className="rounded-lg bg-amber-50 p-3">
              Mật khẩu tạm: <code className="text-base font-bold">{res.temporaryPassword}</code>
              <p className="mt-1 text-xs text-amber-800">Chỉ hiện một lần. Gửi riêng cho phụ huynh và nhắc đổi mật khẩu sau khi đăng nhập.</p>
            </div>
          ) : <p className="text-slate-500">Phụ huynh đã có tài khoản – dùng mật khẩu hiện tại.</p>}
          <div className="flex justify-end"><button className="btn-primary" onClick={onClose}>Xong</button></div>
        </div>
      ) : (
        <form className="space-y-3" onSubmit={async (e) => {
          e.preventDefault(); setErr(null);
          try { setRes(await adultApi.post(`/api/classes/${classId}/students/${student.id}/parents`, { email, displayName })); }
          catch (x) { setErr(errorMessage(x)); }
        }}>
          <div><label className="label">Email phụ huynh</label><input type="email" className="input" required value={email} onChange={(e) => setEmail(e.target.value)} /></div>
          <div><label className="label">Tên hiển thị</label><input className="input" required placeholder={`Mẹ bé ${student.givenName}`} value={displayName} onChange={(e) => setDisplayName(e.target.value)} /></div>
          {err && <p className="text-sm text-red-600">{err}</p>}
          <div className="flex justify-end gap-2"><button type="button" className="btn-secondary" onClick={onClose}>Huỷ</button><button className="btn-primary">Liên kết</button></div>
        </form>
      )}
    </Modal>
  );
}
