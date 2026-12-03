"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useRef, useState } from "react";
import { ApiError, errorMessage, studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { ENCOURAGE, MASTERY, PRAISE, pick } from "@/lib/constants";
import type { Answer, Mastery, QuestionBody } from "@/lib/types";
import QuestionPlayer, { defaultAnswer, isAnswered, type Feedback } from "@/components/questions/QuestionPlayer";
import { Celebrate, KidError, KidLoading, Stars, useStudent } from "@/components/kid/KidShell";

interface SkillOption { skillId: string; code: string; description: string; strand: string | null; mastery: Mastery; recentAccuracy: number; attempts: number; reviewDue: boolean; questionCount: number }
interface SkillMenu { gradeLevel: number; recommendedSkillId: string | null; recommendationReason: string | null; skills: SkillOption[] }
interface PracticeQuestion { id: string; type: string; level: string | null; body: QuestionBody }
interface SessionView { sessionId: string; skill: { id: string; code: string; description: string }; target: number; answered: number; correct: number; question: PracticeQuestion | null; finished: boolean }
interface PracticeFeedback {
  correct: boolean; parts: Record<string, boolean> | null; solution: QuestionBody | null; explanation: string | null;
  answered: number; correctCount: number; target: number; mastery: Mastery; recentAccuracy: number; finished: boolean;
  next: PracticeQuestion | null; leveledUp: boolean;
}

const STRAND_ICON: Record<string, string> = { "Số và phép tính": "🔢", "Hình học và đo lường": "📐", "Thống kê và xác suất": "📊" };

export default function PracticePage() {
  return <Suspense fallback={<KidLoading />}><Practice /></Suspense>;
}

function Practice() {
  const params = useSearchParams();
  const { refreshRewards } = useStudent();
  const menu = useLoad(() => studentApi.get<SkillMenu>("/api/student/practice/skills"));
  const [session, setSession] = useState<SessionView | null>(null);
  const [question, setQuestion] = useState<PracticeQuestion | null>(null);
  const [answer, setAnswer] = useState<Answer | null>(null);
  const [feedback, setFeedback] = useState<PracticeFeedback | null>(null);
  const [next, setNext] = useState<PracticeQuestion | null>(null);
  const [praise, setPraise] = useState("");
  const [summary, setSummary] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const shownAt = useRef(Date.now());
  const autoStarted = useRef(false);

  async function start(skillId?: string) {
    setBusy(true);
    setError(null);
    try {
      const s = await studentApi.post<SessionView>("/api/student/practice/sessions", skillId ? { skillId } : {});
      setSession(s);
      setSummary(s.finished || !s.question);
      show(s.question);
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError && e.code === "SCREEN_TIME_EXCEEDED") window.location.reload();
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    const skill = params.get("skill");
    if (skill && !autoStarted.current) {
      autoStarted.current = true;
      void start(skill);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  function show(q: PracticeQuestion | null) {
    setQuestion(q);
    setAnswer(q ? defaultAnswer(q.body) : null);
    setFeedback(null);
    setNext(null);
    shownAt.current = Date.now();
  }

  async function check() {
    if (!session || !question || !answer) return;
    setBusy(true);
    try {
      const fb = await studentApi.post<PracticeFeedback>(`/api/student/practice/sessions/${session.sessionId}/answers`,
        { questionId: question.id, answer, durationMs: Date.now() - shownAt.current });
      setFeedback(fb);
      setNext(fb.next);
      setPraise(fb.correct ? pick(PRAISE) : pick(ENCOURAGE));
      setSession({ ...session, answered: fb.answered, correct: fb.correctCount, finished: fb.finished });
      if (fb.correct) refreshRewards();
    } catch (e) {
      setError(errorMessage(e));
      if (e instanceof ApiError && e.code === "SCREEN_TIME_EXCEEDED") window.location.reload();
    } finally {
      setBusy(false);
    }
  }

  function finish() {
    if (session) studentApi.post(`/api/student/practice/sessions/${session.sessionId}/end`).catch(() => {});
    setSession(null);
    setSummary(false);
    setQuestion(null);
    setFeedback(null);
    menu.reload();
    refreshRewards();
  }

  // ----- Màn chọn kỹ năng -----
  if (!session) {
    if (menu.loading) return <KidLoading />;
    if (menu.error || !menu.data) return <KidError message={menu.error ?? ""} onRetry={menu.reload} />;
    const rec = menu.data.skills.find((s) => s.skillId === menu.data!.recommendedSkillId);
    const strands = Array.from(new Set(menu.data.skills.map((s) => s.strand ?? "Khác")));
    return (
      <div className="space-y-6">
        <h1 className="text-3xl font-extrabold">🧮 Luyện Toán lớp {menu.data.gradeLevel}</h1>
        {error && <KidError message={error} />}
        {rec && (
          <button onClick={() => start(rec.skillId)} disabled={busy}
            className="kid-card flex w-full items-center gap-4 bg-gradient-to-r from-sun-300 to-sun-200 text-left transition hover:-translate-y-1">
            <span className="animate-floaty text-6xl">🎯</span>
            <span className="flex-1">
              <span className="block text-lg font-bold text-amber-800">{menu.data.recommendationReason ?? "Gợi ý cho con"}</span>
              <span className="block text-2xl font-extrabold">{rec.description}</span>
            </span>
            <span className="kid-btn-primary">Bắt đầu ➜</span>
          </button>
        )}
        {strands.map((strand) => (
          <section key={strand}>
            <h2 className="mb-3 text-2xl font-bold text-slate-600">{STRAND_ICON[strand] ?? "📘"} {strand}</h2>
            <div className="grid gap-4 sm:grid-cols-2">
              {menu.data!.skills.filter((s) => (s.strand ?? "Khác") === strand).map((s) => (
                <button key={s.skillId} onClick={() => start(s.skillId)} disabled={busy || s.questionCount === 0}
                  className="kid-card text-left transition hover:-translate-y-1 disabled:opacity-50">
                  <div className="flex items-center justify-between">
                    <span className={`chip text-base ${MASTERY[s.mastery].color}`}>{MASTERY[s.mastery].kid}</span>
                    <Stars n={s.mastery === "MASTERED" ? 3 : s.mastery === "NEEDS_REVIEW" ? 2 : s.mastery === "LEARNING" ? 1 : 0} size="text-2xl" />
                  </div>
                  <p className="mt-2 text-xl font-bold">{s.description}</p>
                  {s.reviewDue && <p className="text-lg text-amber-700">🔁 Đến lúc ôn lại</p>}
                </button>
              ))}
            </div>
          </section>
        ))}
      </div>
    );
  }

  // ----- Hết phiên -----
  if (summary) {
    const ratio = session.answered ? session.correct / session.answered : 0;
    return (
      <div className="kid-card mx-auto max-w-xl animate-pop text-center">
        <Celebrate show={ratio >= 0.7} />
        <div className="text-7xl">{ratio >= 0.8 ? "🏆" : ratio >= 0.5 ? "🌟" : "💪"}</div>
        <h1 className="text-3xl font-extrabold">Xong phiên luyện tập!</h1>
        <p className="mt-2 text-2xl">Con làm đúng <b className="text-brand-600">{session.correct}/{session.answered}</b> câu</p>
        <div className="mt-2"><Stars n={ratio >= 0.9 ? 3 : ratio >= 0.7 ? 2 : ratio > 0 ? 1 : 0} /></div>
        {feedback && <p className="mt-2 text-xl">Kỹ năng: <span className={`chip text-base ${MASTERY[feedback.mastery].color}`}>{MASTERY[feedback.mastery].kid}</span></p>}
        <div className="mt-5 flex justify-center gap-3">
          <button className="kid-btn-sun" onClick={() => start(session.skill.id)} disabled={busy}>Luyện tiếp 🔁</button>
          <button className="kid-btn-ghost" onClick={finish}>Chọn bài khác</button>
        </div>
      </div>
    );
  }

  if (!question) return <KidLoading />;
  const progress = Math.min(100, Math.round((session.answered / session.target) * 100));
  const fbForPlayer: Feedback | null = feedback ? { correct: feedback.correct, parts: feedback.parts ?? undefined, solution: feedback.solution } : null;

  return (
    <div className="mx-auto max-w-3xl">
      <div className="mb-4 flex items-center gap-3">
        <button onClick={finish} className="rounded-2xl bg-white px-3 py-2 text-xl font-bold" aria-label="Dừng">✕</button>
        <div className="h-6 flex-1 overflow-hidden rounded-full bg-white">
          <div className="h-full rounded-full bg-brand-400 transition-all" style={{ width: `${progress}%` }} />
        </div>
        <span className="text-xl font-extrabold">{session.answered}/{session.target}</span>
      </div>
      <p className="mb-2 text-lg font-bold text-slate-500">{session.skill.description}</p>

      <div className="kid-card animate-pop" key={question.id}>
        <QuestionPlayer body={question.body} answer={answer} onChange={setAnswer} feedback={fbForPlayer} />
      </div>

      {feedback && (
        <div className={`mt-4 animate-pop rounded-[28px] p-5 ${feedback.correct ? "bg-brand-100" : "bg-sun-100"}`}>
          <p className="text-3xl font-extrabold">{feedback.correct ? "🎉 " : "🤗 "}{praise}</p>
          {feedback.leveledUp && <p className="mt-1 text-xl font-bold text-brand-700">⬆️ Con lên mức khó hơn rồi đấy!</p>}
          {!feedback.correct && feedback.explanation && <p className="mt-2 text-xl">💡 {feedback.explanation}</p>}
        </div>
      )}

      {error && <p className="mt-3 rounded-2xl bg-berry-100 p-3 text-center text-lg font-bold text-berry-500">{error}</p>}

      <div className="mt-5 flex justify-end">
        {!feedback ? (
          <button className="kid-btn-primary" disabled={busy || !question || !isAnswered(question.body, answer)} onClick={check}>Kiểm tra ✓</button>
        ) : next ? (
          <button className="kid-btn-primary" onClick={() => show(next)}>Câu tiếp ➜</button>
        ) : (
          <button className="kid-btn-primary" onClick={() => setSummary(true)}>Xem kết quả ➜</button>
        )}
      </div>
    </div>
  );
}
