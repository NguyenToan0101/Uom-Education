"use client";

import Link from "next/link";
import { useState } from "react";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { avatar, MASTERY } from "@/lib/constants";
import { dueLabel, fmtRelative, pct } from "@/lib/format";
import type { Mastery } from "@/lib/types";
import { ErrorBox, Loading, Stat } from "./AdultShell";

interface StudentOverview { studentId: string; givenName: string; avatar: string; answered: number; accuracy: number; minutes: number; activeDays: number; lastActiveAt: string | null; masteredSkills: number; reviewDueSkills: number; flags: string[] }
interface SkillSummary { skillId: string; code: string; description: string; subjectCode: string; studentsPracticed: number; studentsMastered: number; averageAccuracy: number }
interface Cell { studentId: string; skillId: string; mastery: Mastery; accuracy: number; attempts: number; reviewDue: boolean }
interface HomeworkStats { homeworkId: string; title: string; status: string; dueAt: string | null; studentCount: number; submittedCount: number; averagePercent: number | null; needsGradingCount: number }
export interface ClassDashboard { classId: string; className: string; gradeLevel: number; days: number; studentCount: number; totalAnswered: number; accuracy: number; activeStudents: number; students: StudentOverview[]; skills: SkillSummary[]; matrix: Cell[]; homework: HomeworkStats[] }

const CELL: Record<Mastery, string> = {
  NOT_STARTED: "bg-slate-100 text-slate-400",
  LEARNING: "bg-sky-200 text-sky-900",
  NEEDS_REVIEW: "bg-amber-200 text-amber-900",
  MASTERED: "bg-brand-400 text-white",
};

const FLAG: Record<string, { label: string; cls: string }> = {
  INACTIVE: { label: "Không học", cls: "bg-slate-100 text-slate-700" },
  LOW_ACCURACY: { label: "Đúng thấp", cls: "bg-red-100 text-red-700" },
  REVIEW_DUE: { label: "Cần ôn", cls: "bg-amber-100 text-amber-800" },
};

/** Báo cáo lớp: chỉ số, danh sách học sinh có cờ cảnh báo, bản đồ nhiệt học sinh × kỹ năng. */
export default function ClassReport({ classId, studentHref }: { classId: string; studentHref: (id: string) => string }) {
  const [days, setDays] = useState(14);
  const { data, error, loading, reload } = useLoad(() => adultApi.get<ClassDashboard>(`/api/dashboard/classes/${classId}?days=${days}`), [classId, days]);
  if (loading && !data) return <Loading />;
  if (error || !data) return <ErrorBox message={error ?? ""} onRetry={reload} />;
  const cell = (s: string, k: string) => data.matrix.find((c) => c.studentId === s && c.skillId === k);

  return (
    <div className="space-y-6">
      <div className="flex items-center gap-2 text-sm">
        <span className="text-slate-500">Khoảng thời gian:</span>
        {[7, 14, 30].map((d) => (
          <button key={d} onClick={() => setDays(d)} className={`rounded-full px-3 py-1 ${d === days ? "bg-brand-600 text-white" : "bg-white text-slate-600 ring-1 ring-slate-200"}`}>{d} ngày</button>
        ))}
      </div>
      <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
        <Stat label="Học sinh có học" value={`${data.activeStudents}/${data.studentCount}`} />
        <Stat label="Số câu đã làm" value={data.totalAnswered} />
        <Stat label="Tỉ lệ đúng" value={pct(data.accuracy)} tone={data.accuracy < 0.6 ? "text-red-600" : "text-brand-700"} />
        <Stat label="Bài cần chấm" value={data.homework.reduce((a, h) => a + h.needsGradingCount, 0)} />
      </div>

      <section className="card overflow-x-auto">
        <h3 className="border-b border-slate-100 px-4 py-3 font-semibold">Học sinh</h3>
        <table className="w-full min-w-[720px]">
          <thead className="bg-slate-50"><tr>
            <th className="th">Học sinh</th><th className="th">Câu đã làm</th><th className="th">Tỉ lệ đúng</th><th className="th">Phút học</th>
            <th className="th">Ngày học</th><th className="th">Lần cuối</th><th className="th">Kỹ năng</th><th className="th">Lưu ý</th>
          </tr></thead>
          <tbody className="divide-y divide-slate-100">
            {data.students.map((s) => (
              <tr key={s.studentId} className="hover:bg-slate-50">
                <td className="td"><Link href={studentHref(s.studentId)} className="font-medium text-brand-700 hover:underline">{avatar(s.avatar)} {s.givenName}</Link></td>
                <td className="td">{s.answered}</td>
                <td className={`td font-semibold ${s.answered >= 10 && s.accuracy < 0.6 ? "text-red-600" : ""}`}>{s.answered ? pct(s.accuracy) : "—"}</td>
                <td className="td">{s.minutes}</td>
                <td className="td">{s.activeDays}/{data.days}</td>
                <td className="td text-slate-500">{fmtRelative(s.lastActiveAt)}</td>
                <td className="td"><span className="text-brand-700">{s.masteredSkills} ✓</span>{s.reviewDueSkills > 0 && <span className="ml-2 text-amber-700">{s.reviewDueSkills} ôn</span>}</td>
                <td className="td space-x-1">{s.flags.map((f) => <span key={f} className={`chip ${FLAG[f]?.cls}`}>{FLAG[f]?.label ?? f}</span>)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="card overflow-x-auto">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 px-4 py-3">
          <h3 className="font-semibold">Bản đồ kỹ năng</h3>
          <div className="ml-auto flex flex-wrap gap-2 text-xs">
            {(Object.keys(CELL) as Mastery[]).map((m) => <span key={m} className={`chip ${CELL[m]}`}>{MASTERY[m].label}</span>)}
          </div>
        </div>
        {data.skills.length === 0 ? <p className="p-4 text-sm text-slate-500">Chưa có dữ liệu luyện tập.</p> : (
          <table className="min-w-full text-xs">
            <thead><tr>
              <th className="th sticky left-0 bg-white">Kỹ năng</th>
              {data.students.map((s) => <th key={s.studentId} className="px-1 py-2 text-center font-semibold text-slate-600">{s.givenName}</th>)}
              <th className="th">Lớp</th>
            </tr></thead>
            <tbody>
              {data.skills.map((k) => (
                <tr key={k.skillId} className="border-t border-slate-100">
                  <td className="sticky left-0 max-w-[280px] bg-white px-3 py-1.5" title={k.description}>
                    <span className="font-mono text-[11px] text-slate-400">{k.code}</span><br />
                    <span className="line-clamp-1">{k.description}</span>
                  </td>
                  {data.students.map((s) => {
                    const c = cell(s.studentId, k.skillId);
                    const m = c?.mastery ?? "NOT_STARTED";
                    return (
                      <td key={s.studentId} className="px-1 py-1 text-center">
                        <span className={`inline-grid h-8 w-12 place-items-center rounded ${CELL[m]} ${c?.reviewDue ? "ring-2 ring-amber-500" : ""}`}
                          title={c ? `${MASTERY[m].label} · ${pct(c.accuracy)} · ${c.attempts} câu` : "Chưa làm"}>
                          {c && c.attempts > 0 ? pct(c.accuracy) : "·"}
                        </span>
                      </td>
                    );
                  })}
                  <td className="whitespace-nowrap px-3 text-slate-600">{k.studentsMastered}/{data.studentCount} thạo · {pct(k.averageAccuracy)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {data.homework.length > 0 && (
        <section className="card overflow-x-auto">
          <h3 className="border-b border-slate-100 px-4 py-3 font-semibold">Bài tập gần đây</h3>
          <table className="w-full">
            <thead className="bg-slate-50"><tr><th className="th">Bài</th><th className="th">Hạn</th><th className="th">Đã nộp</th><th className="th">Điểm TB</th><th className="th">Chờ chấm</th></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {data.homework.map((h) => (
                <tr key={h.homeworkId} className="hover:bg-slate-50">
                  <td className="td"><Link className="text-brand-700 hover:underline" href={`/giao-vien/bai-tap/${h.homeworkId}`}>{h.title}</Link></td>
                  <td className="td">{dueLabel(h.dueAt)}</td>
                  <td className="td">{h.submittedCount}/{h.studentCount}</td>
                  <td className="td">{h.averagePercent == null ? "—" : `${Math.round(h.averagePercent)}%`}</td>
                  <td className="td">{h.needsGradingCount > 0 ? <span className="chip bg-amber-100 text-amber-800">{h.needsGradingCount}</span> : "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </div>
  );
}
