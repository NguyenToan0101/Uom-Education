"use client";

import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { QUESTION_TYPES } from "@/lib/constants";
import type { Level, QuestionBody, QuestionType, QuestionView, SkillRef } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import QuestionEditor from "./QuestionEditor";
import type { LessonNode } from "./ContentPicker";

interface Suggested { type: QuestionType; level: Level; skill_code: string; skillId?: string; body: QuestionBody; explanation: string; warnings: { code: string; message: string }[] }
interface SuggestResponse { questions: Suggested[]; model: string; cached: boolean }

/**
 * AI gợi ý câu hỏi cho một bài học. Câu gợi ý KHÔNG tự vào ngân hàng: giáo viên xem, sửa rồi lưu.
 * Dùng LLM miễn phí cấu hình ở ai-service (Gemini / Groq / OpenRouter / Ollama).
 */
export default function AiSuggestPanel({ lesson, skills, onSaved }: { lesson: LessonNode; skills: SkillRef[]; onSaved: (q: QuestionView) => void }) {
  const [types, setTypes] = useState<QuestionType[]>(["SINGLE_CHOICE", "FILL_BLANK"]);
  const [count, setCount] = useState(5);
  const [context, setContext] = useState("");
  const [variation, setVariation] = useState(0);
  const [res, setRes] = useState<SuggestResponse | null>(null);
  const [editing, setEditing] = useState<number | null>(null);
  const [saved, setSaved] = useState<Set<number>>(new Set());
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function run(v: number) {
    setBusy(true);
    setErr(null);
    try {
      setRes(await adultApi.post<SuggestResponse>("/api/questions/ai-suggest",
        { lessonId: lesson.id, questionTypes: types, count, contextText: context || null, variation: v }));
      setSaved(new Set());
      setVariation(v);
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  const lessonSkills = skills.filter((s) => lesson.skillIds.includes(s.id));
  return (
    <div className="space-y-4">
      <div className="rounded-lg bg-violet-50 p-3 text-sm text-violet-900">
        ✨ AI gợi ý câu hỏi cho bài <b>{lesson.title}</b>. Câu gợi ý chỉ là bản nháp – thầy cô kiểm tra kỹ đáp án trước khi dùng.
      </div>
      <div className="flex flex-wrap gap-2">
        {(Object.keys(QUESTION_TYPES) as QuestionType[]).map((t) => (
          <label key={t} className={`cursor-pointer rounded-full px-3 py-1 text-xs font-medium ring-1 ${types.includes(t) ? "bg-violet-600 text-white ring-violet-600" : "bg-white text-slate-600 ring-slate-200"}`}>
            <input type="checkbox" className="hidden" checked={types.includes(t)} onChange={(e) => setTypes(e.target.checked ? [...types, t] : types.filter((x) => x !== t))} />
            {QUESTION_TYPES[t]}
          </label>
        ))}
      </div>
      <div className="grid gap-3 sm:grid-cols-4">
        <div><label className="label">Số câu</label><input type="number" min={1} max={10} className="input" value={count} onChange={(e) => setCount(Number(e.target.value))} /></div>
        <div className="sm:col-span-3"><label className="label">Ngữ liệu thêm (tuỳ chọn)</label><input className="input" placeholder="VD: đoạn văn trong SGK, bối cảnh địa phương…" value={context} onChange={(e) => setContext(e.target.value)} /></div>
      </div>
      <div className="flex gap-2">
        <button className="btn bg-violet-600 text-white hover:bg-violet-700" disabled={busy || types.length === 0} onClick={() => void run(0)}>{busy ? "AI đang soạn…" : "✨ Gợi ý"}</button>
        {res && <button className="btn-secondary" disabled={busy} onClick={() => void run(variation + 1)}>🔁 Gợi ý khác</button>}
      </div>
      {err && <p className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{err}</p>}
      {res && (
        <div className="space-y-3">
          <p className="text-xs text-slate-500">Mô hình: {res.model}{res.cached ? " (từ bộ nhớ đệm)" : ""}</p>
          {res.questions.map((q, i) => (
            <div key={i} className={`rounded-xl border p-4 ${saved.has(i) ? "border-brand-300 bg-brand-50/50" : "border-slate-200"}`}>
              {editing === i ? (
                <QuestionEditor skills={skills} onCancel={() => setEditing(null)}
                  initial={{ body: q.body, level: q.level, skillIds: q.skillId ? [q.skillId] : lessonSkills.map((s) => s.id).slice(0, 1), explanation: q.explanation, lessonId: lesson.id, source: "AI_SUGGESTED" }}
                  onSaved={(saved_) => { setSaved(new Set(saved).add(i)); setEditing(null); onSaved(saved_); }} />
              ) : (
                <>
                  <div className="mb-2 flex flex-wrap items-center gap-2 text-xs">
                    <span className="chip bg-slate-100">{QUESTION_TYPES[q.type]}</span>
                    <span className="chip bg-slate-100">{q.level}</span>
                    <span className="chip bg-slate-100 font-mono">{q.skill_code}</span>
                    {q.warnings.map((w) => <span key={w.code} className="chip bg-amber-100 text-amber-800" title={w.message}>⚠ {w.message}</span>)}
                    <span className="flex-1" />
                    {saved.has(i) ? <span className="chip bg-brand-100 text-brand-800">✓ Đã lưu</span> : <button className="btn-secondary" onClick={() => setEditing(i)}>Xem & lưu</button>}
                  </div>
                  <QuestionPlayer body={q.body} answer={null} variant="adult" disabled feedback={{ correct: null, solution: q.body }} />
                  {q.explanation && <p className="mt-2 text-xs text-slate-500">💡 {q.explanation}</p>}
                </>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
