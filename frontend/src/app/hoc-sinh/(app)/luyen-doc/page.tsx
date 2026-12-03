"use client";

import Link from "next/link";
import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { KidError, KidLoading, Stars } from "@/components/kid/KidShell";

interface PassageCard { id: string; title: string; gradeLevel: number; wordCount: number; bestStars: number | null; attempts: number }

export default function ReadingList() {
  const { data, error, loading, reload } = useLoad(() => studentApi.get<PassageCard[]>("/api/student/reading/passages"));
  if (loading) return <KidLoading />;
  if (error) return <KidError message={error} onRetry={reload} />;
  return (
    <div className="space-y-5">
      <h1 className="text-3xl font-extrabold">📖 Luyện đọc to</h1>
      <p className="text-xl text-slate-600">Chọn một bài, bấm micro và đọc thật rõ nhé. Ươm sẽ nghe và chấm sao cho con!</p>
      {(data ?? []).length === 0 && <div className="kid-card text-center text-xl">Chưa có bài đọc nào.</div>}
      <div className="grid gap-4 sm:grid-cols-2">
        {(data ?? []).map((p) => (
          <Link key={p.id} href={`/hoc-sinh/luyen-doc/${p.id}`} className="kid-card flex items-center gap-4 transition hover:-translate-y-1">
            <span className="grid h-16 w-16 place-items-center rounded-3xl bg-berry-100 text-4xl">📖</span>
            <span className="flex-1">
              <span className="block text-2xl font-extrabold">{p.title}</span>
              <span className="block text-lg text-slate-500">{p.wordCount} tiếng · đã đọc {p.attempts} lần</span>
            </span>
            <Stars n={p.bestStars ?? 0} size="text-2xl" />
          </Link>
        ))}
      </div>
    </div>
  );
}
