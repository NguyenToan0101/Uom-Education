"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { ApiError, errorMessage, studentApi } from "@/lib/api";
import { dueLabel, score } from "@/lib/format";
import type { Answer, QuestionBody, StudentHomework } from "@/lib/types";
import QuestionPlayer, { defaultAnswer, isAnswered } from "@/components/questions/QuestionPlayer";
import { KidError, KidLoading } from "@/components/kid/KidShell";

interface StudentQuestion { id: string; type: string; level: string | null; points: number; body: QuestionBody }
interface AttemptSession {
  attemptId: string; homeworkId: string; title: string; instructions: string | null; attemptNo: number; maxAttempts: number;
  dueAt: string | null; questions: StudentQuestion[]; answers: Record<string, Answer>;
}
interface AttemptBrief { attemptId: string; attemptNo: number; score: number | null; maxScore: number | null; needsGrading: boolean; submittedAt: string }

export default function DoHomework() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [info, setInfo] = useState<StudentHomework | null>(null);
  const [past, setPast] = useState<AttemptBrief[]>([]);
  const [session, setSession] = useState<AttemptSession | null>(null);
  const [answers, setAnswers] = useState<Record<string, Answer>>({});
  const [idx, setIdx] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const started = useRef(Date.now());
  const saveTimer = useRef<number | null>(null);

  useEffect(() => {
    studentApi.get<StudentHomework[]>("/api/student/homework")
      .then((l) => setInfo(l.find((h) => h.homeworkId === id) ?? null))
      .catch((e) => setError(errorMessage(e)));
    studentApi.get<AttemptBrief[]>(`/api/student/homework/${id}/results`).then(setPast).catch(() => {});
  }, [id]);

  async function start() {
    setBusy(true);
    setError(null);
    try {
      const s = await studentApi.post<AttemptSession>(`/api/student/homework/${id}/attempts`);
      const init: Record<string, Answer> = { ...s.answers };
      s.questions.forEach((q) => { if (!init[q.id]) { const d = defaultAnswer(q.body); if (d) init[q.id] = d; } });
      setSession(s);
      setAnswers(init);
      setIdx(0);
      started.current = Date.now();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  // Tự lưu câu trả lời (để làm tiếp trên máy khác / khi mất mạng giữa chừng).
  function change(qid: string, a: Answer) {
    setAnswers((prev) => ({ ...prev, [qid]: a }));
    if (!session) return;
    if (saveTimer.current) window.clearTimeout(saveTimer.current);
    saveTimer.current = window.setTimeout(() => {
      studentApi.put(`/api/student/homework/attempts/${session.attemptId}/answers/${qid}`, a).catch(() => {});
    }, 800);
  }

  async function submit() {
    if (!session) return;
    setBusy(true);
    try {
      await studentApi.post(`/api/student/homework/attempts/${session.attemptId}/submit`,
        { answers, durationMs: Date.now() - started.current });
      router.replace(`/hoc-sinh/bai-tap/ket-qua/${session.attemptId}`);
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
      if (e instanceof ApiError && e.code === "SCREEN_TIME_EXCEEDED") window.location.reload();
    }
  }

  if (error && !session) return <KidError message={error} />;
  if (!session) {
    if (!info) return <KidLoading />;
    const canStart = (info.state === "TODO" || info.state === "IN_PROGRESS" || (info.state === "DONE" && info.attemptsUsed < info.maxAttempts));
    return (
      <div className="kid-card mx-auto max-w-xl text-center">
        <div className="text-7xl">📝</div>
        <h1 className="mt-2 text-3xl font-extrabold">{info.title}</h1>
        <p className="mt-1 text-xl text-slate-600">{info.questionCount} câu hỏi · {dueLabel(info.dueAt)} · lần làm {info.attemptsUsed}/{info.maxAttempts}</p>
        {past.length > 0 && (
          <div className="mt-4 space-y-2">
            {past.map((a) => (
              <Link key={a.attemptId} href={`/hoc-sinh/bai-tap/ket-qua/${a.attemptId}`}
                className="flex items-center justify-between rounded-2xl bg-brand-50 px-4 py-2 text-lg hover:bg-brand-100">
                <span>Lần {a.attemptNo}</span>
                <b>{score(a.score, a.maxScore)}{a.needsGrading ? " ⏳" : ""}</b>
              </Link>
            ))}
          </div>
        )}
        {canStart ? (
          <button className="kid-btn-primary mt-6 w-full" onClick={start} disabled={busy}>
            {info.state === "IN_PROGRESS" ? "Làm tiếp ✏️" : info.attemptsUsed > 0 ? "Làm lại 🔁" : "Bắt đầu làm bài ➜"}
          </button>
        ) : (
          <p className="mt-6 text-xl text-slate-500">{info.state === "OVERDUE" ? "Bài đã hết hạn nộp." : info.state === "CLOSED" ? "Thầy cô đã đóng bài này." : "Con đã dùng hết số lần làm."}</p>
        )}
      </div>
    );
  }

  const q = session.questions[idx];
  const done = session.questions.filter((x) => isAnswered(x.body, answers[x.id])).length;
  const last = idx === session.questions.length - 1;

  return (
    <div className="mx-auto max-w-3xl">
      <div className="mb-4 flex items-center gap-3">
        <h1 className="flex-1 truncate text-2xl font-extrabold">{session.title}</h1>
        <span className="rounded-2xl bg-white px-3 py-1 text-lg font-bold">{done}/{session.questions.length} câu</span>
      </div>
      {session.instructions && idx === 0 && <p className="kid-card mb-4 bg-sun-100 text-lg">💡 {session.instructions}</p>}

      <div className="mb-4 flex flex-wrap gap-2">
        {session.questions.map((x, i) => (
          <button key={x.id} onClick={() => setIdx(i)} aria-label={`Câu ${i + 1}`}
            className={`h-11 w-11 rounded-2xl text-lg font-extrabold ${i === idx ? "bg-brand-500 text-white ring-4 ring-brand-200" : isAnswered(x.body, answers[x.id]) ? "bg-brand-200" : "bg-white"}`}>
            {i + 1}
          </button>
        ))}
      </div>

      <div className="kid-card animate-pop" key={q.id}>
        <p className="mb-3 text-lg font-bold text-slate-500">Câu {idx + 1} · {Number(q.points)} điểm</p>
        <QuestionPlayer body={q.body} answer={answers[q.id]} onChange={(a) => change(q.id, a)} />
      </div>

      {error && <p className="mt-3 rounded-2xl bg-berry-100 p-3 text-center text-lg font-bold text-berry-500">{error}</p>}

      <div className="mt-5 flex gap-3">
        <button className="kid-btn-ghost" disabled={idx === 0} onClick={() => setIdx(idx - 1)}>← Trước</button>
        <div className="flex-1" />
        {last ? (
          <button className="kid-btn-primary" onClick={() => setConfirm(true)} disabled={busy}>Nộp bài 📮</button>
        ) : (
          <button className="kid-btn-primary" onClick={() => setIdx(idx + 1)}>Tiếp →</button>
        )}
      </div>

      {confirm && (
        <div className="fixed inset-0 z-50 grid place-items-center bg-black/30 p-4">
          <div className="kid-card max-w-md animate-pop text-center">
            <div className="text-6xl">📮</div>
            <h2 className="text-2xl font-extrabold">Con nộp bài nhé?</h2>
            {done < session.questions.length && (
              <p className="mt-2 text-xl text-berry-500">Còn {session.questions.length - done} câu chưa làm.</p>
            )}
            <div className="mt-5 flex justify-center gap-3">
              <button className="kid-btn-ghost" onClick={() => setConfirm(false)}>Xem lại</button>
              <button className="kid-btn-primary" onClick={submit} disabled={busy}>Nộp luôn</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
