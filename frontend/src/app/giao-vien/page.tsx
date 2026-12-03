"use client";

import Link from "next/link";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { dueLabel, pct } from "@/lib/format";
import type { ClassSummary } from "@/lib/types";
import { Empty, ErrorBox, Loading, PageHeader, useAdult } from "@/components/adult/AdultShell";

interface HomeworkStats { homeworkId: string; title: string; status: string; dueAt: string | null; studentCount: number; submittedCount: number; averagePercent: number | null; needsGradingCount: number }
interface ClassDash { classId: string; className: string; studentCount: number; activeStudents: number; accuracy: number; totalAnswered: number; students: { studentId: string; givenName: string; flags: string[] }[]; homework: HomeworkStats[] }

export default function TeacherHome() {
  const me = useAdult();
  const classes = useLoad(() => adultApi.get<ClassSummary[]>("/api/classes/mine"));
  const dashes = useLoad(async () => {
    const cs = await adultApi.get<ClassSummary[]>("/api/classes/mine");
    return Promise.all(cs.map((c) => adultApi.get<ClassDash>(`/api/dashboard/classes/${c.id}?days=7`)));
  });

  if (classes.loading) return <Loading />;
  if (classes.error) return <ErrorBox message={classes.error} onRetry={classes.reload} />;
  const toGrade = (dashes.data ?? []).flatMap((d) => d.homework.filter((h) => h.needsGradingCount > 0).map((h) => ({ ...h, className: d.className })));
  const attention = (dashes.data ?? []).flatMap((d) => d.students.filter((s) => s.flags.includes("INACTIVE") || s.flags.includes("LOW_ACCURACY")).map((s) => ({ ...s, className: d.className, classId: d.classId })));

  return (
    <div className="space-y-8">
      <PageHeader title={`Xin chào, ${me.displayName}`} subtitle="Tình hình 7 ngày qua của các lớp bạn phụ trách"
        actions={<Link href="/giao-vien/bai-tap/moi" className="btn-primary">+ Giao bài mới</Link>} />

      <section>
        <h2 className="mb-3 text-sm font-semibold uppercase tracking-wide text-slate-500">Lớp của tôi</h2>
        {(classes.data ?? []).length === 0 ? <Empty>Bạn chưa được phân công lớp nào. Liên hệ quản trị trường.</Empty> : (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {(classes.data ?? []).map((c) => {
              const d = dashes.data?.find((x) => x.classId === c.id);
              return (
                <Link key={c.id} href={`/giao-vien/lop/${c.id}`} className="card p-5 transition hover:border-brand-300">
                  <div className="flex items-start justify-between">
                    <div>
                      <p className="text-lg font-bold">Lớp {c.name}</p>
                      <p className="text-sm text-slate-500">Khối {c.gradeLevel} · {c.schoolYear}</p>
                    </div>
                    <span className="chip bg-slate-100 font-mono text-slate-600">{c.classCode}</span>
                  </div>
                  <div className="mt-4 grid grid-cols-3 gap-2 text-center">
                    <div><p className="text-xl font-bold">{c.studentCount}</p><p className="text-xs text-slate-500">học sinh</p></div>
                    <div><p className="text-xl font-bold">{d ? `${d.activeStudents}` : "…"}</p><p className="text-xs text-slate-500">có học</p></div>
                    <div><p className="text-xl font-bold">{d ? pct(d.accuracy) : "…"}</p><p className="text-xs text-slate-500">tỉ lệ đúng</p></div>
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="card">
          <h2 className="border-b border-slate-100 px-5 py-3 font-semibold">✍️ Bài cần chấm</h2>
          {toGrade.length === 0 ? <p className="p-5 text-sm text-slate-500">Không có bài nào chờ chấm. 🎉</p> : (
            <ul className="divide-y divide-slate-100">
              {toGrade.map((h) => (
                <li key={h.homeworkId}>
                  <Link href={`/giao-vien/bai-tap/${h.homeworkId}`} className="flex items-center gap-3 px-5 py-3 hover:bg-slate-50">
                    <span className="flex-1"><span className="block text-sm font-medium">{h.title}</span><span className="text-xs text-slate-500">Lớp {h.className} · {dueLabel(h.dueAt)}</span></span>
                    <span className="chip bg-amber-100 text-amber-800">{h.needsGradingCount} bài</span>
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="card">
          <h2 className="border-b border-slate-100 px-5 py-3 font-semibold">👀 Học sinh cần quan tâm</h2>
          {attention.length === 0 ? <p className="p-5 text-sm text-slate-500">Mọi học sinh đều ổn.</p> : (
            <ul className="divide-y divide-slate-100">
              {attention.map((s) => (
                <li key={s.studentId}>
                  <Link href={`/giao-vien/hoc-sinh/${s.studentId}`} className="flex items-center gap-3 px-5 py-3 hover:bg-slate-50">
                    <span className="flex-1 text-sm"><b>{s.givenName}</b> <span className="text-slate-500">· lớp {s.className}</span></span>
                    {s.flags.includes("INACTIVE") && <span className="chip bg-slate-100 text-slate-700">Không học 3+ ngày</span>}
                    {s.flags.includes("LOW_ACCURACY") && <span className="chip bg-red-100 text-red-700">Tỉ lệ đúng thấp</span>}
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
