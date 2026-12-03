"use client";

import Link from "next/link";
import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import type { ClassSummary } from "@/lib/types";
import { Empty, ErrorBox, Loading, Modal, PageHeader, useAdult } from "@/components/adult/AdultShell";

interface TeacherOption { id: string; displayName: string; email: string }

export default function AdminHome() {
  const me = useAdult();
  if (!me.roles.includes("SCHOOL_ADMIN")) {
    return (
      <div>
        <PageHeader title="Quản trị hệ thống" />
        <Empty>Tài khoản quản trị hệ thống không thuộc trường nào. Vào <Link href="/quan-tri/noi-dung" className="text-brand-700 underline">Nội dung chương trình</Link> để nhập sách, kỹ năng và bài học.</Empty>
      </div>
    );
  }
  return <SchoolAdmin />;
}

function SchoolAdmin() {
  const classes = useLoad(() => adultApi.get<ClassSummary[]>("/api/classes/school"));
  const teachers = useLoad(() => adultApi.get<TeacherOption[]>("/api/classes/school-teachers"));
  const [creating, setCreating] = useState(false);
  const [assigning, setAssigning] = useState<ClassSummary | null>(null);
  const [msg, setMsg] = useState<string | null>(null);

  if (classes.loading) return <Loading />;
  if (classes.error) return <ErrorBox message={classes.error} onRetry={classes.reload} />;
  return (
    <div className="space-y-4">
      <PageHeader title="Lớp & giáo viên" subtitle="Tạo lớp cho năm học, phân công giáo viên. Mỗi lớp có mã riêng để học sinh đăng nhập."
        actions={<button className="btn-primary" onClick={() => setCreating(true)}>+ Tạo lớp</button>} />
      {msg && <p className="rounded-lg bg-brand-50 p-3 text-sm text-brand-800">{msg}</p>}
      {(classes.data ?? []).length === 0 ? <Empty>Trường chưa có lớp nào.</Empty> : (
        <div className="card overflow-x-auto">
          <table className="w-full min-w-[600px]">
            <thead className="bg-slate-50"><tr><th className="th">Lớp</th><th className="th">Khối</th><th className="th">Năm học</th><th className="th">Mã lớp</th><th className="th">Sĩ số</th><th className="th"></th></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {(classes.data ?? []).map((c) => (
                <tr key={c.id}>
                  <td className="td font-medium">{c.name}</td><td className="td">{c.gradeLevel}</td><td className="td">{c.schoolYear}</td>
                  <td className="td font-mono">{c.classCode}</td><td className="td">{c.studentCount}</td>
                  <td className="td space-x-1 text-right">
                    <button className="btn-ghost" onClick={() => setAssigning(c)}>Phân công GV</button>
                    <Link href={`/giao-vien/lop/${c.id}`} className="btn-ghost">Quản lý học sinh</Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {creating && <CreateClass teachers={teachers.data ?? []} onClose={() => setCreating(false)} onDone={(c) => { setCreating(false); setMsg(`Đã tạo lớp ${c.name} – mã lớp ${c.classCode}.`); classes.reload(); }} />}
      {assigning && <AssignTeacher cls={assigning} teachers={teachers.data ?? []} onClose={() => setAssigning(null)} onDone={(m) => { setAssigning(null); setMsg(m); }} />}
    </div>
  );
}

function schoolYearNow() {
  const d = new Date();
  const y = d.getMonth() >= 7 ? d.getFullYear() : d.getFullYear() - 1;
  return `${y}-${y + 1}`;
}

function CreateClass({ teachers, onClose, onDone }: { teachers: TeacherOption[]; onClose: () => void; onDone: (c: ClassSummary) => void }) {
  const [name, setName] = useState("");
  const [grade, setGrade] = useState(1);
  const [year, setYear] = useState(schoolYearNow());
  const [homeroom, setHomeroom] = useState("");
  const [err, setErr] = useState<string | null>(null);
  return (
    <Modal title="Tạo lớp" onClose={onClose}>
      <form className="space-y-3" onSubmit={async (e) => {
        e.preventDefault(); setErr(null);
        try { onDone(await adultApi.post<ClassSummary>("/api/classes", { name, gradeLevel: grade, schoolYear: year, homeroomTeacherId: homeroom || null })); }
        catch (x) { setErr(errorMessage(x)); }
      }}>
        <div className="grid grid-cols-3 gap-3">
          <div><label className="label">Tên lớp</label><input className="input" required maxLength={20} placeholder="2A" value={name} onChange={(e) => setName(e.target.value)} /></div>
          <div><label className="label">Khối</label><select className="input" value={grade} onChange={(e) => setGrade(Number(e.target.value))}>{[1, 2, 3, 4, 5].map((g) => <option key={g} value={g}>{g}</option>)}</select></div>
          <div><label className="label">Năm học</label><input className="input" pattern="\d{4}-\d{4}" value={year} onChange={(e) => setYear(e.target.value)} /></div>
        </div>
        <div><label className="label">Giáo viên chủ nhiệm</label>
          <select className="input" value={homeroom} onChange={(e) => setHomeroom(e.target.value)}><option value="">(chưa chọn)</option>{teachers.map((t) => <option key={t.id} value={t.id}>{t.displayName} – {t.email}</option>)}</select></div>
        {err && <p className="text-sm text-red-600">{err}</p>}
        <div className="flex justify-end gap-2"><button type="button" className="btn-secondary" onClick={onClose}>Huỷ</button><button className="btn-primary">Tạo</button></div>
      </form>
    </Modal>
  );
}

function AssignTeacher({ cls, teachers, onClose, onDone }: { cls: ClassSummary; teachers: TeacherOption[]; onClose: () => void; onDone: (m: string) => void }) {
  const [teacherId, setTeacherId] = useState(teachers[0]?.id ?? "");
  const [homeroom, setHomeroom] = useState(false);
  const [err, setErr] = useState<string | null>(null);
  return (
    <Modal title={`Phân công giáo viên – lớp ${cls.name}`} onClose={onClose}>
      <select className="input" value={teacherId} onChange={(e) => setTeacherId(e.target.value)}>{teachers.map((t) => <option key={t.id} value={t.id}>{t.displayName} – {t.email}</option>)}</select>
      <label className="mt-3 flex items-center gap-2 text-sm"><input type="checkbox" checked={homeroom} onChange={(e) => setHomeroom(e.target.checked)} /> Giáo viên chủ nhiệm</label>
      {err && <p className="mt-2 text-sm text-red-600">{err}</p>}
      <div className="mt-4 flex justify-end gap-2">
        <button className="btn-secondary" onClick={onClose}>Huỷ</button>
        <button className="btn-primary" disabled={!teacherId} onClick={async () => {
          try { await adultApi.post(`/api/classes/${cls.id}/teachers`, { teacherId, homeroom }); onDone(`Đã phân công giáo viên cho lớp ${cls.name}.`); } catch (x) { setErr(errorMessage(x)); }
        }}>Lưu</button>
      </div>
    </Modal>
  );
}
