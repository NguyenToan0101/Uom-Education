"use client";

import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { QUESTION_TYPES } from "@/lib/constants";
import type { Choice, Level, QuestionBody, QuestionType, QuestionView, RubricItem, SkillRef } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";

const uid = (p: string, xs: { id: string }[]) => {
  let i = xs.length + 1;
  while (xs.some((x) => x.id === `${p}${i}`)) i++;
  return `${p}${i}`;
};

export function emptyBody(type: QuestionType): QuestionBody {
  switch (type) {
    case "SINGLE_CHOICE": return { type, stem: "", options: [{ id: "a", text: "" }, { id: "b", text: "" }, { id: "c", text: "" }, { id: "d", text: "" }], correctOptionId: "a" };
    case "MULTIPLE_CHOICE": return { type, stem: "", options: [{ id: "a", text: "" }, { id: "b", text: "" }, { id: "c", text: "" }, { id: "d", text: "" }], correctOptionIds: ["a"] };
    case "TRUE_FALSE": return { type, stem: "", statements: [{ id: "s1", text: "", answer: true }, { id: "s2", text: "", answer: false }] };
    case "MATCHING": return { type, stem: "Nối cho đúng:", left: [{ id: "l1", text: "" }, { id: "l2", text: "" }], right: [{ id: "r1", text: "" }, { id: "r2", text: "" }], pairs: { l1: "r1", l2: "r2" } };
    case "ORDERING": return { type, stem: "Sắp xếp theo thứ tự đúng:", items: [{ id: "i1", text: "" }, { id: "i2", text: "" }, { id: "i3", text: "" }], correctOrder: ["i1", "i2", "i3"] };
    case "FILL_BLANK": return { type, stem: "5 + 3 = {{b1}}", blanks: { b1: ["8"] } };
    case "SHORT_ANSWER": return { type, stem: "", sampleAnswer: "", rubric: [{ criterion: "Đúng ý", points: 1, guidance: "" }] };
    case "ESSAY": return { type, stem: "", sampleAnswer: "", rubric: [{ criterion: "Nội dung", points: 2, guidance: "" }, { criterion: "Diễn đạt", points: 1, guidance: "" }] };
  }
}

export interface Draft { body: QuestionBody; level: Level | null; skillIds: string[]; explanation: string; lessonId: string | null; source?: string }

/**
 * Soạn/sửa câu hỏi. Lưu trực tiếp (POST/PUT /api/questions) và trả về câu đã lưu.
 * `skills`: kỹ năng có thể gắn (của sách/bài đang chọn).
 */
export default function QuestionEditor({ initial, questionId, skills, onSaved, onCancel }: {
  initial: Draft; questionId?: string; skills: SkillRef[]; onSaved: (q: QuestionView) => void; onCancel: () => void;
}) {
  const [d, setD] = useState<Draft>(initial);
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [preview, setPreview] = useState(false);
  const b = d.body;
  const setBody = (body: QuestionBody) => setD({ ...d, body });

  async function save(approve: boolean) {
    setBusy(true);
    setErr(null);
    try {
      const payload = { body: d.body, level: d.level, lessonId: d.lessonId, skillIds: d.skillIds, explanation: d.explanation || null, approve, source: d.source };
      const q = questionId ? await adultApi.put<QuestionView>(`/api/questions/${questionId}`, payload) : await adultApi.post<QuestionView>("/api/questions", payload);
      if (approve && q.status !== "APPROVED") onSaved(await adultApi.post<QuestionView>(`/api/questions/${q.id}/approve`));
      else onSaved(q);
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-3">
        <div>
          <label className="label">Loại câu</label>
          <select className="input" value={b.type} disabled={!!questionId}
            onChange={(e) => setBody({ ...emptyBody(e.target.value as QuestionType), stem: b.stem })}>
            {Object.entries(QUESTION_TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <div>
          <label className="label">Mức độ (TT27)</label>
          <select className="input" value={d.level ?? ""} onChange={(e) => setD({ ...d, level: (e.target.value || null) as Level | null })}>
            <option value="">—</option><option value="M1">M1 – Nhận biết</option><option value="M2">M2 – Kết nối</option><option value="M3">M3 – Vận dụng</option>
          </select>
        </div>
        <div>
          <label className="label">Kỹ năng</label>
          <select className="input" multiple size={Math.min(4, Math.max(2, skills.length))} value={d.skillIds}
            onChange={(e) => setD({ ...d, skillIds: Array.from(e.target.selectedOptions).map((o) => o.value) })}>
            {skills.map((s) => <option key={s.id} value={s.id} title={s.description}>{s.code} – {s.description}</option>)}
          </select>
        </div>
      </div>

      <div>
        <label className="label">Đề bài {b.type === "FILL_BLANK" && <span className="font-normal text-slate-500">– đánh dấu chỗ trống bằng {"{{b1}}"}, {"{{b2}}"}…</span>}</label>
        <textarea className="input min-h-20" value={b.stem} onChange={(e) => {
          if (b.type === "FILL_BLANK") {
            const ids = Array.from(e.target.value.matchAll(/\{\{(\w+)\}\}/g)).map((m) => m[1]);
            const blanks = Object.fromEntries(ids.map((id) => [id, b.blanks[id] ?? [""]]));
            setBody({ ...b, stem: e.target.value, blanks });
          } else setBody({ ...b, stem: e.target.value } as QuestionBody);
        }} />
      </div>

      {(b.type === "SINGLE_CHOICE" || b.type === "MULTIPLE_CHOICE") && (
        <ListEditor label="Phương án (tích ô = đáp án đúng)" items={b.options} prefix="o"
          onChange={(options) => {
            if (b.type === "SINGLE_CHOICE") setBody({ ...b, options, correctOptionId: options.some((o) => o.id === b.correctOptionId) ? b.correctOptionId : options[0]?.id });
            else setBody({ ...b, options, correctOptionIds: (b.correctOptionIds ?? []).filter((id) => options.some((o) => o.id === id)) });
          }}
          marker={(o) => b.type === "SINGLE_CHOICE"
            ? <input type="radio" checked={b.correctOptionId === o.id} onChange={() => setBody({ ...b, correctOptionId: o.id })} aria-label="Đáp án đúng" />
            : <input type="checkbox" checked={(b.correctOptionIds ?? []).includes(o.id)} aria-label="Đáp án đúng"
                onChange={(e) => setBody({ ...b, correctOptionIds: e.target.checked ? [...(b.correctOptionIds ?? []), o.id] : (b.correctOptionIds ?? []).filter((x) => x !== o.id) })} />} />
      )}

      {b.type === "TRUE_FALSE" && (
        <ListEditor label="Các nhận định (chọn Đúng/Sai)" items={b.statements} prefix="s"
          onChange={(statements) => setBody({ ...b, statements: statements.map((s) => ({ ...s, answer: (s as typeof b.statements[number]).answer ?? true })) })}
          marker={(s) => (
            <select className="rounded border border-slate-300 px-1 text-sm" value={String((s as typeof b.statements[number]).answer)}
              onChange={(e) => setBody({ ...b, statements: b.statements.map((x) => (x.id === s.id ? { ...x, answer: e.target.value === "true" } : x)) })}>
              <option value="true">Đúng</option><option value="false">Sai</option>
            </select>
          )} />
      )}

      {b.type === "MATCHING" && (
        <div className="grid gap-4 sm:grid-cols-2">
          <ListEditor label="Cột trái" items={b.left} prefix="l"
            onChange={(left) => setBody({ ...b, left, pairs: Object.fromEntries(left.map((l) => [l.id, b.pairs?.[l.id] ?? b.right[0]?.id ?? ""])) })}
            marker={(l) => (
              <select className="rounded border border-slate-300 px-1 text-sm" value={b.pairs?.[l.id] ?? ""} aria-label="Nối với"
                onChange={(e) => setBody({ ...b, pairs: { ...(b.pairs ?? {}), [l.id]: e.target.value } })}>
                {b.right.map((r, i) => <option key={r.id} value={r.id}>→ {i + 1}</option>)}
              </select>
            )} />
          <ListEditor label="Cột phải (số thứ tự để nối)" items={b.right} prefix="r" numbered
            onChange={(right) => setBody({ ...b, right, pairs: Object.fromEntries(Object.entries(b.pairs ?? {}).map(([k, v]) => [k, right.some((r) => r.id === v) ? v : right[0]?.id ?? ""])) })} />
        </div>
      )}

      {b.type === "ORDERING" && (
        <ListEditor label="Các mục theo THỨ TỰ ĐÚNG (học sinh sẽ thấy xáo trộn)" items={b.items} prefix="i" numbered
          onChange={(items) => setBody({ ...b, items, correctOrder: items.map((i) => i.id) })} />
      )}

      {b.type === "FILL_BLANK" && (
        <div className="space-y-2">
          <label className="label">Đáp án chấp nhận cho từng chỗ trống (cách nhau bằng dấu |)</label>
          {Object.keys(b.blanks).length === 0 && <p className="text-sm text-amber-700">Chưa có chỗ trống nào trong đề.</p>}
          {Object.entries(b.blanks).map(([id, vals]) => (
            <div key={id} className="flex items-center gap-2">
              <code className="w-16 text-sm">{`{{${id}}}`}</code>
              <input className="input" value={vals.join(" | ")} onChange={(e) => setBody({ ...b, blanks: { ...b.blanks, [id]: e.target.value.split("|").map((x) => x.trim()) } })} />
            </div>
          ))}
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={!!b.caseSensitive} onChange={(e) => setBody({ ...b, caseSensitive: e.target.checked })} /> Phân biệt chữ hoa/thường</label>
        </div>
      )}

      {(b.type === "SHORT_ANSWER" || b.type === "ESSAY") && (
        <div className="space-y-3">
          <div><label className="label">Đáp án mẫu</label><textarea className="input min-h-16" value={b.sampleAnswer ?? ""} onChange={(e) => setBody({ ...b, sampleAnswer: e.target.value })} /></div>
          <RubricEditor rubric={b.rubric ?? []} onChange={(rubric) => setBody({ ...b, rubric })} />
        </div>
      )}

      <div><label className="label">Lời giải thích (hiện cho học sinh sau khi làm)</label>
        <textarea className="input min-h-14" value={d.explanation} onChange={(e) => setD({ ...d, explanation: e.target.value })} /></div>

      <div className="flex flex-wrap items-center gap-2 border-t border-slate-100 pt-4">
        <button type="button" className="btn-ghost" onClick={() => setPreview(!preview)}>{preview ? "Ẩn xem trước" : "👁 Xem như học sinh"}</button>
        <div className="flex-1" />
        {err && <p className="w-full text-sm text-red-600 sm:w-auto">{err}</p>}
        <button type="button" className="btn-secondary" onClick={onCancel}>Huỷ</button>
        <button type="button" className="btn-secondary" disabled={busy} onClick={() => void save(false)}>Lưu nháp</button>
        <button type="button" className="btn-primary" disabled={busy || d.skillIds.length === 0} onClick={() => void save(true)}>Lưu & duyệt</button>
      </div>
      {d.skillIds.length === 0 && <p className="text-xs text-amber-700">Chọn ít nhất một kỹ năng.</p>}
      {preview && <div className="rounded-xl bg-gradient-to-b from-sky2-100 to-brand-50 p-4"><div className="kid-card"><QuestionPlayer body={b} answer={null} onChange={() => {}} /></div></div>}
    </div>
  );
}

function ListEditor({ label, items, prefix, onChange, marker, numbered }: {
  label: string; items: Choice[]; prefix: string; onChange: (xs: Choice[]) => void; marker?: (x: Choice) => React.ReactNode; numbered?: boolean;
}) {
  return (
    <div>
      <label className="label">{label}</label>
      <div className="space-y-2">
        {items.map((it, i) => (
          <div key={it.id} className="flex items-center gap-2">
            {numbered ? <span className="w-6 text-center text-sm text-slate-500">{i + 1}</span> : marker?.(it)}
            <input className="input" value={it.text} onChange={(e) => onChange(items.map((x) => (x.id === it.id ? { ...x, text: e.target.value } : x)))} />
            {numbered && marker?.(it)}
            {numbered && <>
              <button type="button" className="btn-ghost px-2" disabled={i === 0} onClick={() => { const n = [...items]; [n[i - 1], n[i]] = [n[i], n[i - 1]]; onChange(n); }}>↑</button>
            </>}
            <button type="button" className="btn-ghost px-2 text-red-600" disabled={items.length <= 2} onClick={() => onChange(items.filter((x) => x.id !== it.id))} aria-label="Xoá">✕</button>
          </div>
        ))}
      </div>
      <button type="button" className="mt-2 text-sm text-brand-700 hover:underline" onClick={() => onChange([...items, { id: uid(prefix, items), text: "" }])}>+ Thêm dòng</button>
    </div>
  );
}

function RubricEditor({ rubric, onChange }: { rubric: RubricItem[]; onChange: (r: RubricItem[]) => void }) {
  return (
    <div>
      <label className="label">Tiêu chí chấm (AI dùng để gợi ý điểm)</label>
      {rubric.map((r, i) => (
        <div key={i} className="mb-2 grid grid-cols-12 gap-2">
          <input className="input col-span-4" placeholder="Tiêu chí" value={r.criterion} onChange={(e) => onChange(rubric.map((x, j) => (j === i ? { ...x, criterion: e.target.value } : x)))} />
          <input className="input col-span-2" type="number" step="0.25" min="0.25" value={r.points} onChange={(e) => onChange(rubric.map((x, j) => (j === i ? { ...x, points: Number(e.target.value) } : x)))} />
          <input className="input col-span-5" placeholder="Hướng dẫn chấm" value={r.guidance ?? ""} onChange={(e) => onChange(rubric.map((x, j) => (j === i ? { ...x, guidance: e.target.value } : x)))} />
          <button type="button" className="btn-ghost col-span-1 text-red-600" onClick={() => onChange(rubric.filter((_, j) => j !== i))}>✕</button>
        </div>
      ))}
      <button type="button" className="text-sm text-brand-700 hover:underline" onClick={() => onChange([...rubric, { criterion: "", points: 1, guidance: "" }])}>+ Thêm tiêu chí</button>
    </div>
  );
}
