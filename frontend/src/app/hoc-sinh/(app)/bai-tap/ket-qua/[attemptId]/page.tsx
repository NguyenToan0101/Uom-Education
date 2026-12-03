"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { score } from "@/lib/format";
import type { Answer, QuestionBody } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import { Celebrate, KidError, KidLoading } from "@/components/kid/KidShell";

interface ResultItem {
  questionId: string; position: number; type: string; points: number; body: QuestionBody; answer: Answer | null;
  correct: boolean | null; score: number | null; pendingTeacher: boolean; parts: Record<string, boolean> | null;
  solution: QuestionBody | null; explanation: string | null; feedback: string | null;
}
interface AttemptResult {
  attemptId: string; homeworkId: string; title: string; attemptNo: number; maxAttempts: number; attemptsLeft: number;
  score: number | null; maxScore: number | null; needsGrading: boolean; answersRevealed: boolean; submittedAt: string; items: ResultItem[];
}

export default function HomeworkResult() {
  const { attemptId } = useParams<{ attemptId: string }>();
  const { data, error, loading } = useLoad(() => studentApi.get<AttemptResult>(`/api/student/homework/attempts/${attemptId}/result`), [attemptId]);
  if (loading) return <KidLoading />;
  if (error || !data) return <KidError message={error ?? "Không tìm thấy"} />;
  const ratio = data.score != null && data.maxScore ? Number(data.score) / Number(data.maxScore) : 0;
  const face = ratio >= 0.9 ? "🤩" : ratio >= 0.7 ? "😊" : ratio >= 0.5 ? "🙂" : "💪";

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <Celebrate show={ratio >= 0.8} />
      <div className="kid-card animate-pop text-center">
        <div className="text-7xl">{face}</div>
        <h1 className="text-3xl font-extrabold">{data.title}</h1>
        <p className="mt-2 text-5xl font-extrabold text-brand-600">{score(data.score, data.maxScore)}</p>
        {data.needsGrading && <p className="mt-2 text-xl text-amber-700">⏳ Có câu thầy cô sẽ chấm thêm, điểm có thể cao hơn nhé.</p>}
        <p className="mt-1 text-lg text-slate-500">Lần {data.attemptNo}/{data.maxAttempts}</p>
        <div className="mt-4 flex justify-center gap-3">
          {data.attemptsLeft > 0 && <Link href={`/hoc-sinh/bai-tap/${data.homeworkId}`} className="kid-btn-sun">Làm lại 🔁</Link>}
          <Link href="/hoc-sinh/bai-tap" className="kid-btn-ghost">Về danh sách</Link>
        </div>
        {!data.answersRevealed && <p className="mt-3 text-lg text-slate-500">🔒 Đáp án sẽ hiện khi con làm hết lượt hoặc khi hết hạn.</p>}
      </div>

      {data.items.map((it) => (
        <div key={it.questionId} className="kid-card">
          <div className="mb-2 flex items-center justify-between text-lg font-bold">
            <span className="text-slate-500">Câu {it.position}</span>
            <span className={it.pendingTeacher ? "text-amber-700" : it.correct ? "text-brand-700" : "text-berry-500"}>
              {it.pendingTeacher ? "⏳ Chờ chấm" : `${it.correct ? "✅" : "❌"} ${score(it.score, it.points)}`}
            </span>
          </div>
          <QuestionPlayer body={it.body} answer={it.answer} disabled
            feedback={{ correct: it.pendingTeacher ? null : it.correct, parts: it.parts ?? undefined, solution: it.solution }} />
          {it.explanation && <p className="mt-3 rounded-2xl bg-sky2-100 p-3 text-lg">💡 {it.explanation}</p>}
          {it.feedback && <p className="mt-3 rounded-2xl bg-sun-100 p-3 text-lg">👩‍🏫 Thầy cô nhận xét: {it.feedback}</p>}
        </div>
      ))}
    </div>
  );
}
