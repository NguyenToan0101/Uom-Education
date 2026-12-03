"use client";

import { useState } from "react";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { avatar, MASTERY } from "@/lib/constants";
import { dueLabel, fmtRelative, pct, score } from "@/lib/format";
import type { SkillProgressView, StudentHomework } from "@/lib/types";
import { ErrorBox, Loading, Stat } from "./AdultShell";
import ReadingAttemptList from "./ReadingAttemptList";

interface Daily { date: string; answered: number; correct: number; durationMs: number }
export interface StudentDashboard {
  studentId: string; givenName: string; avatar: string; className: string; gradeLevel: number; days: number;
  summary: { answered: number; correct: number; accuracy: number; minutes: number; activeDays: number };
  daily: Daily[]; skills: SkillProgressView[]; homework: StudentHomework[];
}

/** Báo cáo một học sinh – dùng chung cho giáo viên và phụ huynh. */
export default function StudentReport({ studentId, header }: { studentId: string; header?: (d: StudentDashboard) => React.ReactNode }) {
  const [days, setDays] = useState(14);
  const { data, error, loading, reload } = useLoad(() => adultApi.get<StudentDashboard>(`/api/dashboard/students/${studentId}?days=${days}`), [studentId, days]);
  if (loading && !data) return <Loading />;
  if (error || !data) return <ErrorBox message={error ?? ""} onRetry={reload} />;
  const max = Math.max(1, ...data.daily.map((d) => d.answered));

  return (
    <div className="space-y-6">
      {header ? header(data) : (
        <div className="flex items-center gap-3">
          <span className="text-4xl">{avatar(data.avatar)}</span>
          <div><h1 className="text-2xl font-bold">{data.givenName}</h1><p className="text-sm text-slate-500">Lớp {data.className}</p></div>
        </div>
      )}
      <div className="flex items-center gap-2 text-sm">
        {[7, 14, 30].map((d) => (
          <button key={d} onClick={() => setDays(d)} className={`rounded-full px-3 py-1 ${d === days ? "bg-brand-600 text-white" : "bg-white text-slate-600 ring-1 ring-slate-200"}`}>{d} ngày</button>
        ))}
      </div>
      <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
        <Stat label="Câu đã làm" value={data.summary.answered} />
        <Stat label="Tỉ lệ đúng" value={data.summary.answered ? pct(data.summary.accuracy) : "—"} />
        <Stat label="Thời gian học" value={`${data.summary.minutes} phút`} />
        <Stat label="Số ngày học" value={`${data.summary.activeDays}/${data.days}`} />
      </div>

      <section className="card p-4">
        <h3 className="mb-3 font-semibold">Hoạt động theo ngày</h3>
        <div className="flex h-36 items-end gap-1">
          {data.daily.map((d) => {
            const h = (d.answered / max) * 100;
            const acc = d.answered ? d.correct / d.answered : 0;
            return (
              <div key={d.date} className="group relative flex flex-1 flex-col items-center justify-end" style={{ height: "100%" }}>
                <div className="w-full rounded-t bg-brand-200" style={{ height: `${h}%` }}>
                  <div className="w-full rounded-t bg-brand-500" style={{ height: `${acc * 100}%`, marginTop: `${(1 - acc) * 100}%` }} />
                </div>
                <span className="mt-1 text-[10px] text-slate-400">{d.date.slice(8, 10)}/{d.date.slice(5, 7)}</span>
                <span className="pointer-events-none absolute -top-8 z-10 hidden whitespace-nowrap rounded bg-slate-800 px-2 py-1 text-xs text-white group-hover:block">
                  {d.answered} câu · đúng {d.correct} · {Math.round(d.durationMs / 60000)} phút
                </span>
              </div>
            );
          })}
        </div>
        <p className="mt-2 text-xs text-slate-500"><span className="inline-block h-2 w-3 rounded bg-brand-500" /> câu đúng <span className="ml-2 inline-block h-2 w-3 rounded bg-brand-200" /> câu sai</p>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="card">
          <h3 className="border-b border-slate-100 px-4 py-3 font-semibold">Kỹ năng</h3>
          {data.skills.length === 0 ? <p className="p-4 text-sm text-slate-500">Chưa luyện kỹ năng nào.</p> : (
            <ul className="divide-y divide-slate-100">
              {data.skills.map((s) => (
                <li key={s.skillId} className="flex items-center gap-3 px-4 py-2.5">
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm">{s.skillDescription}</span>
                    <span className="text-xs text-slate-400">{s.skillCode} · {s.attempts} câu · lần cuối {fmtRelative(s.lastPracticedAt)}</span>
                  </span>
                  <span className="text-sm font-semibold">{pct(s.recentAccuracy)}</span>
                  <span className={`chip ${MASTERY[s.mastery].color}`}>{MASTERY[s.mastery].label}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="card">
          <h3 className="border-b border-slate-100 px-4 py-3 font-semibold">Bài tập về nhà</h3>
          {data.homework.length === 0 ? <p className="p-4 text-sm text-slate-500">Chưa có bài tập.</p> : (
            <ul className="divide-y divide-slate-100">
              {data.homework.map((h) => (
                <li key={h.homeworkId} className="flex items-center gap-3 px-4 py-2.5 text-sm">
                  <span className="flex-1">{h.title}<span className="block text-xs text-slate-400">{dueLabel(h.dueAt)}</span></span>
                  <span>{h.bestScore != null ? score(h.bestScore, h.maxScore) : ""}</span>
                  <HwState state={h.state} grading={h.needsGrading} />
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      <section>
        <h3 className="mb-2 font-semibold">Luyện đọc gần đây</h3>
        <ReadingAttemptList path={`/api/reading/students/${studentId}/attempts`} showStudent={false} />
      </section>
    </div>
  );
}

function HwState({ state, grading }: { state: StudentHomework["state"]; grading: boolean }) {
  const map = { TODO: ["Chưa làm", "bg-slate-100 text-slate-700"], IN_PROGRESS: ["Đang làm", "bg-sky-100 text-sky-800"], DONE: ["Đã nộp", "bg-brand-100 text-brand-800"], OVERDUE: ["Quá hạn", "bg-red-100 text-red-700"], CLOSED: ["Đã đóng", "bg-slate-100 text-slate-500"] } as const;
  const [l, c] = map[state];
  return <span className={`chip ${c}`}>{l}{grading ? " · chờ chấm" : ""}</span>;
}

