"use client";

import Link from "next/link";
import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { dueLabel, score } from "@/lib/format";
import { SUBJECTS } from "@/lib/constants";
import type { StudentHomework } from "@/lib/types";
import { KidError, KidLoading } from "@/components/kid/KidShell";

const STATE: Record<StudentHomework["state"], { label: string; color: string; icon: string }> = {
  TODO: { label: "Chưa làm", color: "bg-sun-200", icon: "📝" },
  IN_PROGRESS: { label: "Đang làm dở", color: "bg-sky2-300", icon: "✏️" },
  DONE: { label: "Đã nộp", color: "bg-brand-200", icon: "✅" },
  OVERDUE: { label: "Quá hạn", color: "bg-berry-300", icon: "⏰" },
  CLOSED: { label: "Đã đóng", color: "bg-slate-200", icon: "🔒" },
};

export default function HomeworkList() {
  const { data, error, loading, reload } = useLoad(() => studentApi.get<StudentHomework[]>("/api/student/homework"));
  if (loading) return <KidLoading />;
  if (error) return <KidError message={error} onRetry={reload} />;
  const list = data ?? [];
  const open = list.filter((h) => h.state === "TODO" || h.state === "IN_PROGRESS");
  const done = list.filter((h) => !(h.state === "TODO" || h.state === "IN_PROGRESS"));

  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-extrabold">📒 Bài tập về nhà</h1>
      {list.length === 0 && <div className="kid-card text-center text-xl">Thầy cô chưa giao bài nào. Con đi luyện Toán nhé! 🧮</div>}
      {open.length > 0 && <Group title="Cần làm" items={open} />}
      {done.length > 0 && <Group title="Đã xong" items={done} />}
    </div>
  );
}

function Group({ title, items }: { title: string; items: StudentHomework[] }) {
  return (
    <section>
      <h2 className="mb-3 text-2xl font-bold text-slate-600">{title}</h2>
      <div className="grid gap-4 sm:grid-cols-2">
        {items.map((h) => {
          const st = STATE[h.state];
          return (
            <Link key={h.homeworkId} href={`/hoc-sinh/bai-tap/${h.homeworkId}`} className="kid-card flex gap-4 transition hover:-translate-y-1">
              <span className={`grid h-16 w-16 shrink-0 place-items-center rounded-3xl text-4xl ${st.color}`}>{st.icon}</span>
              <span className="flex-1">
                <span className="block text-xl font-extrabold">{h.title}</span>
                <span className="block text-base text-slate-500">
                  {h.subjectCode ? SUBJECTS[h.subjectCode] ?? h.subjectCode : ""} · {h.questionCount} câu · {st.label}
                </span>
                <span className="mt-1 block text-lg">
                  {h.bestScore != null ? <>Điểm: <b>{score(h.bestScore, h.maxScore)}</b>{h.needsGrading && " ⏳"}</> : dueLabel(h.dueAt)}
                </span>
              </span>
            </Link>
          );
        })}
      </div>
    </section>
  );
}
