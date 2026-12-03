"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { ApiError, adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { fmtDateTime, score } from "@/lib/format";
import { QUESTION_TYPES } from "@/lib/constants";
import type { Answer, QuestionView } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import { ErrorBox, Loading, PageHeader } from "@/components/adult/AdultShell";
import type { HomeworkDetail } from "@/components/adult/HomeworkTable";

interface ItemResult { correct: boolean | null; score: number | null; maxScore: number; manual: boolean; teacherGraded: boolean; parts: Record<string, boolean> | null; feedback: string | null }
interface ReviewItem { position: number; points: number; question: QuestionView; answer: Answer | null; result: ItemResult | null }
interface AttemptReview {
  attemptId: string; homeworkId: string; studentId: string; studentName: string; attemptNo: number; status: string; score: number | null;
  maxScore: number | null; needsGrading: boolean; late: boolean; startedAt: string; submittedAt: string | null; durationMs: number | null; items: ReviewItem[];
}
interface EssaySuggestion { criteria: { criterion: string; score: number; maxPoints: number; comment: string }[]; total: number; maxTotal: number; feedbackForStudent: string; confidence: string; model: string }

export default function GradeAttempt() {
  const { id, attemptId } = useParams<{ id: string; attemptId: string }>();
  const { data, error, loading, setData } = useLoad(() => adultApi.get<AttemptReview>(`/api/homework/${id}/attempts/${attemptId}`), [id, attemptId]);
  const detail = useLoad(() => adultApi.get<HomeworkDetail>(`/api/homework/${id}`), [id, data?.needsGrading]);

  if (loading) return <Loading />;
  if (error || !data) return <ErrorBox message={error ?? ""} />;
  const queue = (detail.data?.students ?? []).filter((s) => s.needsGrading && s.latestAttemptId && s.latestAttemptId !== attemptId);

  return (
    <div className="space-y-5">
      <PageHeader title={`Bài làm của ${data.studentName}`} back={{ href: `/giao-vien/bai-tap/${id}`, label: "Chi tiết bài" }}
        subtitle={<>Lần {data.attemptNo} · nộp {fmtDateTime(data.submittedAt)}{data.late && " · nộp muộn"}{data.durationMs ? ` · làm trong ${Math.round(data.durationMs / 60000)} phút` : ""}</>}
        actions={<>
          <span className="rounded-lg bg-white px-3 py-2 text-lg font-bold ring-1 ring-slate-200">{score(data.score, data.maxScore)}</span>
          {queue[0] && <Link className="btn-primary" href={`/giao-vien/bai-tap/${id}/cham/${queue[0].latestAttemptId}`}>Bài tiếp: {queue[0].givenName} →</Link>}
        </>} />
      {!data.needsGrading && <p className="rounded-lg bg-brand-50 p-3 text-sm text-brand-800">✓ Bài đã chấm xong.{queue.length === 0 && " Không còn bài nào chờ chấm."}</p>}
      {data.items.map((it) => (
        <ItemCard key={it.question.id} it={it} homeworkId={id} attemptId={attemptId} onGraded={setData} />
      ))}
    </div>
  );
}

function ItemCard({ it, homeworkId, attemptId, onGraded }: { it: ReviewItem; homeworkId: string; attemptId: string; onGraded: (r: AttemptReview) => void }) {
  const r = it.result;
  const manual = it.question.type === "SHORT_ANSWER" || it.question.type === "ESSAY";
  const [val, setVal] = useState<string>(r?.score != null && r.teacherGraded ? String(r.score) : "");
  const [fb, setFb] = useState(r?.feedback ?? "");
  const [ai, setAi] = useState<EssaySuggestion | null>(null);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  async function suggest() {
    setBusy(true); setErr(null);
    try {
      const s = await adultApi.post<EssaySuggestion>(`/api/homework/${homeworkId}/attempts/${attemptId}/questions/${it.question.id}/ai-grade`);
      setAi(s);
      setVal(String(s.total));
      setFb(s.feedbackForStudent);
    } catch (e) {
      setErr(e instanceof ApiError && e.code === "CONSENT_REQUIRED" ? "Phụ huynh chưa đồng ý cho dùng AI với bài của học sinh này – vui lòng chấm tay." : errorMessage(e));
    } finally { setBusy(false); }
  }
  async function save() {
    setBusy(true); setErr(null);
    try {
      onGraded(await adultApi.post<AttemptReview>(`/api/homework/${homeworkId}/attempts/${attemptId}/grades`, { questionId: it.question.id, score: Number(val), feedback: fb || null }));
    } catch (e) { setErr(errorMessage(e)); } finally { setBusy(false); }
  }

  const status = !r ? <span className="chip bg-slate-100 text-slate-600">Bỏ trống</span>
    : r.correct === null && !r.teacherGraded ? <span className="chip bg-amber-100 text-amber-800">Chờ chấm</span>
    : <span className={`chip ${r.correct ? "bg-brand-100 text-brand-800" : "bg-red-100 text-red-700"}`}>{score(r.score, it.points)}{r.teacherGraded ? " · GV chấm" : ""}</span>;

  return (
    <section className={`card p-4 ${manual && r?.correct === null && !r.teacherGraded ? "ring-2 ring-amber-300" : ""}`}>
      <div className="mb-2 flex items-center gap-2 text-xs text-slate-500">
        <span>Câu {it.position} · {Number(it.points)} điểm · {QUESTION_TYPES[it.question.type]}</span>
        <span className="flex-1" />{status}
      </div>
      <QuestionPlayer body={it.question.body} answer={it.answer} variant="adult" disabled
        feedback={manual ? null : { correct: r?.correct ?? false, parts: r?.parts ?? undefined, solution: it.question.body }} />
      {manual && (
        <div className="mt-4 grid gap-4 lg:grid-cols-2">
          <div className="space-y-2 text-sm">
            {it.question.body.type !== "FILL_BLANK" && "sampleAnswer" in it.question.body && it.question.body.sampleAnswer && <p className="rounded-lg bg-slate-50 p-3"><b>Đáp án mẫu:</b> {it.question.body.sampleAnswer}</p>}
            {"rubric" in it.question.body && it.question.body.rubric && it.question.body.rubric.length > 0 && (
              <ul className="rounded-lg bg-slate-50 p-3">{it.question.body.rubric.map((x) => <li key={x.criterion}>• <b>{x.criterion}</b> ({x.points}đ){x.guidance ? ` – ${x.guidance}` : ""}</li>)}</ul>
            )}
            {ai && (
              <div className="rounded-lg border border-violet-200 bg-violet-50 p-3">
                <p className="font-semibold text-violet-900">✨ AI gợi ý: {ai.total}/{ai.maxTotal} {ai.confidence === "low" && <span className="chip ml-1 bg-amber-100 text-amber-800">độ tin cậy thấp</span>}</p>
                <ul className="mt-1 space-y-0.5">{ai.criteria.map((c) => <li key={c.criterion}>• {c.criterion}: {c.score}/{c.maxPoints} – {c.comment}</li>)}</ul>
                <p className="mt-1 text-xs text-violet-700">Mô hình {ai.model}. Điểm đã quy đổi về thang của câu – thầy cô quyết định điểm cuối.</p>
              </div>
            )}
          </div>
          <div className="space-y-2">
            <div className="flex items-end gap-2">
              <div className="w-32"><label className="label">Điểm (tối đa {Number(it.points)})</label>
                <input type="number" step="0.25" min="0" max={it.points} className="input" value={val} onChange={(e) => setVal(e.target.value)} /></div>
              <button className="btn bg-violet-600 text-white hover:bg-violet-700" disabled={busy || !it.answer} onClick={() => void suggest()}>✨ AI gợi ý điểm</button>
            </div>
            <div><label className="label">Nhận xét cho học sinh</label><textarea className="input min-h-20" value={fb} onChange={(e) => setFb(e.target.value)} /></div>
            {err && <p className="text-sm text-red-600">{err}</p>}
            <div className="flex justify-end"><button className="btn-primary" disabled={busy || val === "" || Number(val) > Number(it.points)} onClick={() => void save()}>{r?.teacherGraded ? "Cập nhật điểm" : "Lưu điểm"}</button></div>
          </div>
        </div>
      )}
    </section>
  );
}
