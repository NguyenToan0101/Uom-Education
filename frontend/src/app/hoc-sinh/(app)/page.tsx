"use client";

import Link from "next/link";
import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { dueLabel } from "@/lib/format";
import { MASTERY } from "@/lib/constants";
import type { StudentHomework, SkillProgressView } from "@/lib/types";
import { KidLoading, useStudent } from "@/components/kid/KidShell";

export default function StudentHome() {
  const { me, rewards } = useStudent();
  const hw = useLoad(() => studentApi.get<StudentHomework[]>("/api/student/homework"));
  const skills = useLoad(() => studentApi.get<SkillProgressView[]>(`/api/students/${me.id}/skill-progress`), [me.id]);

  const todo = (hw.data ?? []).filter((h) => h.state === "TODO" || h.state === "IN_PROGRESS");
  const review = (skills.data ?? []).filter((s) => s.reviewDue).slice(0, 3);

  return (
    <div className="space-y-6">
      <section className="kid-card flex flex-col items-center gap-4 bg-gradient-to-r from-brand-400 to-brand-500 text-white sm:flex-row">
        <span className="animate-floaty text-7xl">🌱</span>
        <div className="flex-1 text-center sm:text-left">
          <h1 className="text-3xl font-extrabold">Hôm nay mình học gì nhỉ?</h1>
          <p className="text-xl opacity-90">
            {rewards && rewards.currentStreak > 0
              ? `Con đã học ${rewards.currentStreak} ngày liền rồi. Giữ chuỗi 🔥 nhé!`
              : "Làm một bài nhỏ để bắt đầu chuỗi ngày học nào!"}
          </p>
        </div>
        <Link href="/hoc-sinh/luyen-toan" className="kid-btn-sun">Luyện Toán ngay ➜</Link>
      </section>

      <section>
        <h2 className="mb-3 text-2xl font-extrabold">📒 Bài tập của con</h2>
        {hw.loading ? <KidLoading /> : todo.length === 0 ? (
          <div className="kid-card text-center text-xl">🎉 Con đã làm hết bài tập rồi. Giỏi quá!</div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2">
            {todo.slice(0, 4).map((h) => (
              <Link key={h.homeworkId} href={`/hoc-sinh/bai-tap/${h.homeworkId}`}
                className="kid-card flex items-center gap-4 transition hover:-translate-y-1">
                <span className="grid h-16 w-16 place-items-center rounded-3xl bg-sun-200 text-4xl">{h.state === "IN_PROGRESS" ? "✏️" : "📝"}</span>
                <span className="flex-1">
                  <span className="block text-xl font-extrabold">{h.title}</span>
                  <span className="block text-lg text-slate-500">{h.questionCount} câu · {dueLabel(h.dueAt)}</span>
                </span>
                <span className="text-3xl">➜</span>
              </Link>
            ))}
          </div>
        )}
      </section>

      <section className="grid gap-4 sm:grid-cols-3">
        <Link href="/hoc-sinh/luyen-toan" className="kid-card flex flex-col items-center bg-sky2-100 transition hover:-translate-y-1">
          <span className="text-6xl">🧮</span><span className="text-2xl font-extrabold">Luyện Toán</span>
          <span className="text-lg text-slate-600">Câu hỏi vừa sức con</span>
        </Link>
        <Link href="/hoc-sinh/luyen-doc" className="kid-card flex flex-col items-center bg-berry-100 transition hover:-translate-y-1">
          <span className="text-6xl">📖</span><span className="text-2xl font-extrabold">Luyện đọc</span>
          <span className="text-lg text-slate-600">Đọc to và nhận sao</span>
        </Link>
        <Link href="/hoc-sinh/phan-thuong" className="kid-card flex flex-col items-center bg-sun-100 transition hover:-translate-y-1">
          <span className="text-6xl">🏆</span><span className="text-2xl font-extrabold">Phần thưởng</span>
          <span className="text-lg text-slate-600">{rewards?.badges.length ?? 0} huy hiệu</span>
        </Link>
      </section>

      {review.length > 0 && (
        <section>
          <h2 className="mb-3 text-2xl font-extrabold">🔁 Ôn lại một chút nhé</h2>
          <div className="grid gap-3 sm:grid-cols-3">
            {review.map((s) => (
              <Link key={s.skillId} href={`/hoc-sinh/luyen-toan?skill=${s.skillId}`} className="kid-card transition hover:-translate-y-1">
                <span className={`chip ${MASTERY[s.mastery].color} text-base`}>{MASTERY[s.mastery].kid}</span>
                <p className="mt-2 text-xl font-bold">{s.skillDescription}</p>
              </Link>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
