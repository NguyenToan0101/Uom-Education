"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { QUESTION_TYPES, SUBJECTS } from "@/lib/constants";
import { toLocalInput } from "@/lib/format";
import type { ClassSummary, QuestionView, SkillRef } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import ContentPicker, { type ContentSelection } from "./ContentPicker";
import QuestionEditor, { emptyBody } from "./QuestionEditor";
import AiSuggestPanel from "./AiSuggestPanel";
import { Modal } from "./AdultShell";

export interface ComposerInitial {
  id?: string; classId: string; title: string; instructions: string; subjectCode: string; dueAt: string | null;
  maxAttempts: number; showAnswers: string; items: { question: QuestionView; points: number }[];
}

export default function HomeworkComposer({ initial }: { initial: ComposerInitial }) {
  const router = useRouter();
  const [classes, setClasses] = useState<ClassSummary[]>([]);
  const [f, setF] = useState(initial);
  const [sel, setSel] = useState<ContentSelection>({ tree: null, lesson: null, topic: null });
  const [bank, setBank] = useState<QuestionView[]>([]);
  const [panel, setPanel] = useState<"bank" | "ai" | "new">("bank");
  const [preview, setPreview] = useState<QuestionView | null>(null);
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => { adultApi.get<ClassSummary[]>("/api/classes/mine").then((cs) => { setClasses(cs); if (!f.classId && cs[0]) setF((x) => ({ ...x, classId: cs[0].id })); }).catch(() => {}); }, [f.classId]);
  const grade = classes.find((c) => c.id === f.classId)?.gradeLevel;

  useEffect(() => {
    if (!sel.tree) { setBank([]); return; }
    const q = sel.lesson ? `lessonId=${sel.lesson.id}&` : "";
    adultApi.get<QuestionView[]>(`/api/questions?${q}status=APPROVED&size=100`).then((qs) => {
      const skillIds = new Set(sel.tree!.skills.map((s) => s.id));
      setBank(sel.lesson ? qs : qs.filter((x) => x.skillIds.some((s) => skillIds.has(s))));
    }).catch(() => setBank([]));
    if (sel.tree.textbook.subjectCode) setF((x) => ({ ...x, subjectCode: sel.tree!.textbook.subjectCode }));
  }, [sel]);

  const chosen = new Set(f.items.map((i) => i.question.id));
  const add = (q: QuestionView) => !chosen.has(q.id) && setF((x) => ({ ...x, items: [...x.items, { question: q, points: defaultPoints(q) }] }));
  const total = f.items.reduce((a, i) => a + Number(i.points), 0);
  const skills: SkillRef[] = sel.tree?.skills ?? [];

  async function save(assign: boolean) {
    setBusy(true);
    setErr(null);
    try {
      const payload = {
        classId: f.classId, title: f.title, instructions: f.instructions || null, subjectCode: f.subjectCode || null,
        dueAt: f.dueAt, maxAttempts: f.maxAttempts, showAnswers: f.showAnswers,
        items: f.items.map((i) => ({ questionId: i.question.id, points: i.points })),
      };
      const res = f.id ? await adultApi.put<{ summary: { id: string } }>(`/api/homework/${f.id}`, payload)
        : await adultApi.post<{ summary: { id: string } }>("/api/homework", payload);
      if (assign) await adultApi.post(`/api/homework/${res.summary.id}/assign`);
      router.push(`/giao-vien/bai-tap/${res.summary.id}`);
    } catch (e) {
      setErr(errorMessage(e));
      setBusy(false);
    }
  }

  return (
    <div className="grid gap-6 xl:grid-cols-5">
      <div className="space-y-4 xl:col-span-2">
        <section className="card space-y-3 p-4">
          <h2 className="font-semibold">Thông tin bài</h2>
          <div><label className="label">Lớp</label>
            <select className="input" value={f.classId} disabled={!!f.id} onChange={(e) => setF({ ...f, classId: e.target.value })}>
              {classes.map((c) => <option key={c.id} value={c.id}>Lớp {c.name}</option>)}
            </select></div>
          <div><label className="label">Tên bài</label><input className="input" maxLength={200} value={f.title} onChange={(e) => setF({ ...f, title: e.target.value })} placeholder="VD: Ôn tập phép cộng có nhớ" /></div>
          <div><label className="label">Lời dặn (tuỳ chọn)</label><textarea className="input min-h-14" value={f.instructions} onChange={(e) => setF({ ...f, instructions: e.target.value })} /></div>
          <div className="grid grid-cols-2 gap-3">
            <div><label className="label">Hạn nộp</label><input type="datetime-local" className="input" value={toLocalInput(f.dueAt)} onChange={(e) => setF({ ...f, dueAt: e.target.value ? new Date(e.target.value).toISOString() : null })} /></div>
            <div><label className="label">Số lần làm</label><input type="number" min={1} max={5} className="input" value={f.maxAttempts} onChange={(e) => setF({ ...f, maxAttempts: Number(e.target.value) })} /></div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div><label className="label">Môn</label>
              <select className="input" value={f.subjectCode} onChange={(e) => setF({ ...f, subjectCode: e.target.value })}>
                {Object.entries(SUBJECTS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select></div>
            <div><label className="label">Hiện đáp án</label>
              <select className="input" value={f.showAnswers} onChange={(e) => setF({ ...f, showAnswers: e.target.value })}>
                <option value="AFTER_SUBMIT">Khi hết lượt làm</option><option value="AFTER_DUE">Sau hạn nộp</option><option value="NEVER">Không hiện</option>
              </select></div>
          </div>
        </section>

        <section className="card p-4">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="font-semibold">Câu hỏi đã chọn ({f.items.length})</h2>
            <span className="text-sm text-slate-500">Tổng {total} điểm</span>
          </div>
          {f.items.length === 0 ? <p className="text-sm text-slate-500">Chọn câu hỏi ở khung bên phải.</p> : (
            <ol className="space-y-2">
              {f.items.map((it, i) => (
                <li key={it.question.id} className="flex items-center gap-2 rounded-lg border border-slate-200 p-2 text-sm">
                  <span className="w-5 text-slate-400">{i + 1}</span>
                  <button className="min-w-0 flex-1 truncate text-left hover:text-brand-700" onClick={() => setPreview(it.question)}>{it.question.body.stem}</button>
                  <input type="number" step="0.25" min="0.25" max="10" className="w-16 rounded border border-slate-300 px-1 py-0.5 text-right" value={it.points} aria-label="Điểm"
                    onChange={(e) => setF({ ...f, items: f.items.map((x) => (x.question.id === it.question.id ? { ...x, points: Number(e.target.value) } : x)) })} />
                  <button className="px-1 text-slate-400 hover:text-slate-700" disabled={i === 0} onClick={() => { const n = [...f.items]; [n[i - 1], n[i]] = [n[i], n[i - 1]]; setF({ ...f, items: n }); }}>↑</button>
                  <button className="px-1 text-red-500" onClick={() => setF({ ...f, items: f.items.filter((x) => x.question.id !== it.question.id) })} aria-label="Bỏ">✕</button>
                </li>
              ))}
            </ol>
          )}
          {err && <p className="mt-3 rounded bg-red-50 p-2 text-sm text-red-700">{err}</p>}
          <div className="mt-4 flex justify-end gap-2">
            <button className="btn-secondary" disabled={busy || !f.title || f.items.length === 0} onClick={() => void save(false)}>Lưu nháp</button>
            <button className="btn-primary" disabled={busy || !f.title || f.items.length === 0 || !f.dueAt} onClick={() => void save(true)}>Lưu & giao bài</button>
          </div>
          {!f.dueAt && <p className="mt-1 text-right text-xs text-slate-500">Đặt hạn nộp để giao bài.</p>}
        </section>
      </div>

      <section className="card space-y-4 p-4 xl:col-span-3">
        <ContentPicker grade={grade} onChange={setSel} compact />
        <div className="flex gap-1 border-b border-slate-200">
          {([["bank", "Ngân hàng"], ["ai", "✨ AI gợi ý"], ["new", "+ Soạn câu mới"]] as const).map(([k, l]) => (
            <button key={k} onClick={() => setPanel(k)} className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium ${panel === k ? "border-brand-600 text-brand-700" : "border-transparent text-slate-500"}`}>{l}</button>
          ))}
        </div>
        {panel === "bank" && (
          bank.length === 0 ? <p className="text-sm text-slate-500">Không có câu hỏi đã duyệt cho lựa chọn này.</p> : (
            <ul className="max-h-[60vh] space-y-2 overflow-y-auto pr-1">
              {bank.map((q) => (
                <li key={q.id} className="flex items-start gap-3 rounded-lg border border-slate-200 p-3">
                  <div className="min-w-0 flex-1">
                    <p className="text-sm">{q.body.stem}</p>
                    <p className="mt-1 text-xs text-slate-500">{QUESTION_TYPES[q.type]} · {q.level ?? "—"} · {skills.filter((s) => q.skillIds.includes(s.id)).map((s) => s.code).join(", ")}
                      {q.observedAttempts > 0 && <> · {Math.round((q.observedCorrect / q.observedAttempts) * 100)}% học sinh làm đúng</>}</p>
                  </div>
                  <button className="btn-ghost" onClick={() => setPreview(q)}>Xem</button>
                  <button className={chosen.has(q.id) ? "btn-secondary" : "btn-primary"} disabled={chosen.has(q.id)} onClick={() => add(q)}>{chosen.has(q.id) ? "✓" : "Thêm"}</button>
                </li>
              ))}
            </ul>
          )
        )}
        {panel === "ai" && (sel.lesson ? <AiSuggestPanel lesson={sel.lesson} skills={skills} onSaved={add} /> : <p className="text-sm text-slate-500">Chọn một bài học cụ thể để AI gợi ý câu hỏi.</p>)}
        {panel === "new" && (sel.tree ? (
          <QuestionEditor key={sel.lesson?.id ?? "x"} skills={skills} onCancel={() => setPanel("bank")}
            initial={{ body: emptyBody("SINGLE_CHOICE"), level: "M1", skillIds: sel.lesson?.skillIds.slice(0, 1) ?? [], explanation: "", lessonId: sel.lesson?.id ?? null, source: "TEACHER" }}
            onSaved={(q) => { add(q); setPanel("bank"); }} />
        ) : <p className="text-sm text-slate-500">Chọn sách để soạn câu mới.</p>)}
      </section>

      {preview && (
        <Modal title="Xem trước câu hỏi" onClose={() => setPreview(null)}>
          <QuestionPlayer body={preview.body} answer={null} variant="adult" disabled feedback={{ correct: null, solution: preview.body }} />
          {preview.explanation && <p className="mt-3 text-sm text-slate-600">💡 {preview.explanation}</p>}
        </Modal>
      )}
    </div>
  );
}

function defaultPoints(q: QuestionView): number {
  if ((q.body.type === "SHORT_ANSWER" || q.body.type === "ESSAY") && q.body.rubric?.length) {
    return Math.min(10, q.body.rubric.reduce((a, r) => a + Number(r.points), 0));
  }
  return 1;
}
