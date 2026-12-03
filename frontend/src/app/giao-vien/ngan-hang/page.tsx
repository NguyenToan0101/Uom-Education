"use client";

import { useEffect, useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { QUESTION_TYPES } from "@/lib/constants";
import type { QuestionType, QuestionView } from "@/lib/types";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import ContentPicker, { type ContentSelection } from "@/components/adult/ContentPicker";
import QuestionEditor, { emptyBody } from "@/components/adult/QuestionEditor";
import AiSuggestPanel from "@/components/adult/AiSuggestPanel";
import { Empty, Modal, PageHeader, useAdult } from "@/components/adult/AdultShell";

const STATUS: Record<string, [string, string]> = {
  DRAFT: ["Nháp", "bg-slate-100 text-slate-700"], APPROVED: ["Đã duyệt", "bg-brand-100 text-brand-800"], ARCHIVED: ["Lưu trữ", "bg-slate-200 text-slate-500"],
};
const SOURCE: Record<string, string> = { TEACHER: "Giáo viên", AI_SUGGESTED: "AI gợi ý", IMPORTED: "Nhập", SYSTEM: "Hệ thống" };

export default function QuestionBank() {
  const me = useAdult();
  const [sel, setSel] = useState<ContentSelection>({ tree: null, lesson: null, topic: null });
  const [type, setType] = useState<QuestionType | "">("");
  const [status, setStatus] = useState("");
  const [level, setLevel] = useState("");
  const [page, setPage] = useState(0);
  const [list, setList] = useState<QuestionView[] | null>(null);
  const [editing, setEditing] = useState<QuestionView | "new" | null>(null);
  const [aiOpen, setAiOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);

  async function load() {
    if (!sel.tree) { setList([]); return; }
    const qs = new URLSearchParams({ page: String(page), size: "30" });
    if (sel.lesson) qs.set("lessonId", sel.lesson.id);
    if (type) qs.set("type", type);
    if (status) qs.set("status", status);
    if (level) qs.set("level", level);
    try {
      const res = await adultApi.get<QuestionView[]>(`/api/questions?${qs}`);
      const skillIds = new Set(sel.tree.skills.map((s) => s.id));
      setList(sel.lesson ? res : res.filter((q) => q.skillIds.some((s) => skillIds.has(s))));
    } catch (e) { setMsg(errorMessage(e)); setList([]); }
  }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { void load(); }, [sel, type, status, level, page]);

  const upsert = (q: QuestionView) => setList((l) => (l ? (l.some((x) => x.id === q.id) ? l.map((x) => (x.id === q.id ? q : x)) : [q, ...l]) : [q]));
  const canEdit = (q: QuestionView) => q.schoolId !== null || me.roles.includes("SYSTEM_ADMIN");
  const skills = sel.tree?.skills ?? [];
  const code = (q: QuestionView) => skills.filter((s) => q.skillIds.includes(s.id)).map((s) => s.code).join(", ");

  return (
    <div className="space-y-4">
      <PageHeader title="Ngân hàng câu hỏi" subtitle="Câu hỏi dùng chung của trường + câu mẫu của hệ thống. Chỉ câu đã duyệt mới dùng cho học sinh."
        actions={<>
          <button className="btn-secondary" onClick={() => setImportOpen(true)}>⬆ Nhập JSON</button>
          <button className="btn bg-violet-600 text-white hover:bg-violet-700" disabled={!sel.lesson} title={sel.lesson ? "" : "Chọn một bài học"} onClick={() => setAiOpen(true)}>✨ AI gợi ý</button>
          <button className="btn-primary" disabled={!sel.tree} onClick={() => setEditing("new")}>+ Câu mới</button>
        </>} />
      <div className="card space-y-3 p-4">
        <ContentPicker onChange={(s) => { setPage(0); setSel(s); }} />
        <div className="grid gap-2 sm:grid-cols-3">
          <select className="input" value={type} onChange={(e) => setType(e.target.value as QuestionType | "")}><option value="">Mọi loại câu</option>{Object.entries(QUESTION_TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select>
          <select className="input" value={level} onChange={(e) => setLevel(e.target.value)}><option value="">Mọi mức độ</option><option value="M1">M1</option><option value="M2">M2</option><option value="M3">M3</option></select>
          <select className="input" value={status} onChange={(e) => setStatus(e.target.value)}><option value="">Nháp + đã duyệt</option><option value="DRAFT">Nháp</option><option value="APPROVED">Đã duyệt</option><option value="ARCHIVED">Lưu trữ</option></select>
        </div>
      </div>
      {msg && <p className="rounded-lg bg-brand-50 p-3 text-sm text-brand-800">{msg} <button className="ml-2 underline" onClick={() => setMsg(null)}>Đóng</button></p>}

      {list === null ? null : list.length === 0 ? <Empty>Không có câu hỏi phù hợp.</Empty> : (
        <div className="grid gap-3 lg:grid-cols-2">
          {list.map((q) => {
            const [sl, sc] = STATUS[q.status] ?? [q.status, ""];
            return (
              <div key={q.id} className="card flex flex-col p-4">
                <div className="mb-2 flex flex-wrap items-center gap-1.5 text-xs">
                  <span className={`chip ${sc}`}>{sl}</span>
                  <span className="chip bg-slate-100">{QUESTION_TYPES[q.type]}</span>
                  {q.level && <span className="chip bg-slate-100">{q.level}</span>}
                  <span className="chip bg-slate-100 font-mono">{code(q)}</span>
                  <span className="text-slate-400">{SOURCE[q.source] ?? q.source}{q.schoolId === null ? " · mẫu hệ thống" : ""}</span>
                  {q.observedAttempts >= 5 && <span className="ml-auto text-slate-500">{Math.round((q.observedCorrect / q.observedAttempts) * 100)}% đúng / {q.observedAttempts} lượt</span>}
                </div>
                <div className="flex-1"><QuestionPlayer body={q.body} answer={null} variant="adult" disabled feedback={{ correct: null, solution: q.body }} /></div>
                {canEdit(q) && (
                  <div className="mt-3 flex justify-end gap-1 border-t border-slate-100 pt-2">
                    {q.status !== "ARCHIVED" && <button className="btn-ghost" onClick={async () => { try { upsert(await adultApi.post<QuestionView>(`/api/questions/${q.id}/archive`)); } catch (e) { setMsg(errorMessage(e)); } }}>Lưu trữ</button>}
                    {q.status === "DRAFT" && <button className="btn-secondary" onClick={async () => { try { upsert(await adultApi.post<QuestionView>(`/api/questions/${q.id}/approve`)); } catch (e) { setMsg(errorMessage(e)); } }}>Duyệt</button>}
                    <button className="btn-secondary" onClick={() => setEditing(q)}>Sửa</button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
      {list && (list.length > 0 || page > 0) && (
        <div className="flex justify-center gap-2">
          <button className="btn-secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>← Trước</button>
          <span className="px-3 py-2 text-sm text-slate-500">Trang {page + 1}</span>
          <button className="btn-secondary" disabled={list.length < 30} onClick={() => setPage(page + 1)}>Sau →</button>
        </div>
      )}

      {editing && (
        <Modal title={editing === "new" ? "Câu hỏi mới" : "Sửa câu hỏi"} onClose={() => setEditing(null)} wide>
          <QuestionEditor skills={skills} questionId={editing === "new" ? undefined : editing.id} onCancel={() => setEditing(null)}
            onSaved={(q) => { upsert(q); setEditing(null); }}
            initial={editing === "new"
              ? { body: emptyBody("SINGLE_CHOICE"), level: "M1", skillIds: sel.lesson?.skillIds.slice(0, 1) ?? [], explanation: "", lessonId: sel.lesson?.id ?? null, source: "TEACHER" }
              : { body: editing.body, level: editing.level, skillIds: editing.skillIds, explanation: editing.explanation ?? "", lessonId: editing.lessonId }} />
        </Modal>
      )}
      {aiOpen && sel.lesson && (
        <Modal title="AI gợi ý câu hỏi" onClose={() => setAiOpen(false)} wide>
          <AiSuggestPanel lesson={sel.lesson} skills={skills} onSaved={upsert} />
        </Modal>
      )}
      {importOpen && <ImportModal onClose={() => setImportOpen(false)} onDone={(m) => { setImportOpen(false); setMsg(m); void load(); }} />}
    </div>
  );
}

const SAMPLE = `[
  {
    "body": { "type": "FILL_BLANK", "stem": "7 + 5 = {{b1}}", "blanks": { "b1": ["12"] } },
    "level": "M1",
    "skillCodes": ["TOAN.2.PT.01"],
    "explanation": "7 cộng 3 được 10, thêm 2 được 12."
  }
]`;

function ImportModal({ onClose, onDone }: { onClose: () => void; onDone: (msg: string) => void }) {
  const [text, setText] = useState(SAMPLE);
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  return (
    <Modal title="Nhập câu hỏi hàng loạt (JSON)" onClose={onClose} wide>
      <p className="mb-2 text-sm text-slate-600">Mỗi phần tử gồm <code>body</code> (đúng định dạng 8 loại câu), <code>level</code>, <code>skillCodes</code> (mã kỹ năng), <code>explanation</code>. Câu nhập vào được duyệt ngay cho trường của bạn.</p>
      <textarea className="input min-h-64 font-mono text-xs" value={text} onChange={(e) => setText(e.target.value)} />
      <label className="mt-2 inline-block cursor-pointer text-sm text-brand-700 hover:underline">
        Hoặc chọn tệp .json
        <input type="file" accept=".json,application/json" className="hidden" onChange={async (e) => { const f = e.target.files?.[0]; if (f) setText(await f.text()); }} />
      </label>
      {err && <p className="mt-2 whitespace-pre-line rounded bg-red-50 p-2 text-sm text-red-700">{err}</p>}
      <div className="mt-4 flex justify-end gap-2">
        <button className="btn-secondary" onClick={onClose}>Huỷ</button>
        <button className="btn-primary" disabled={busy} onClick={async () => {
          setErr(null);
          let items: unknown;
          try { items = JSON.parse(text); } catch { setErr("JSON không hợp lệ."); return; }
          if (!Array.isArray(items)) { setErr("Cần một mảng câu hỏi."); return; }
          setBusy(true);
          try {
            const r = await adultApi.post<{ created: number; errors: string[] }>("/api/questions/import", items);
            if (r.errors.length) setErr(`Đã tạo ${r.created} câu. Lỗi:\n${r.errors.join("\n")}`);
            else onDone(`Đã nhập ${r.created} câu hỏi.`);
          } catch (e) { setErr(errorMessage(e)); } finally { setBusy(false); }
        }}>Nhập</button>
      </div>
    </Modal>
  );
}
