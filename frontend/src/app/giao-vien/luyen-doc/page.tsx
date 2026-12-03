"use client";

import { useEffect, useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import type { ClassSummary } from "@/lib/types";
import ReadingAttemptList from "@/components/adult/ReadingAttemptList";
import { Empty, Loading, Modal, PageHeader } from "@/components/adult/AdultShell";

interface Passage { id: string; title: string; body: string; gradeLevel: number; wordCount: number; schoolId: string | null }

export default function TeacherReading() {
  const classes = useLoad(() => adultApi.get<ClassSummary[]>("/api/classes/mine"));
  const [classId, setClassId] = useState<string | null>(null);
  const [tab, setTab] = useState<"luot" | "bai">("luot");
  useEffect(() => { if (!classId && classes.data?.length) setClassId(classes.data[0].id); }, [classes.data, classId]);
  if (classes.loading) return <Loading />;
  const grade = classes.data?.find((c) => c.id === classId)?.gradeLevel ?? 2;

  return (
    <div className="space-y-4">
      <PageHeader title="Luyện đọc" subtitle="Học sinh đọc to, máy nhận dạng giọng nói và đánh dấu tiếng đọc sai / sai dấu. Ghi âm tự xoá sau 7 ngày." />
      <div className="flex flex-wrap items-center gap-2">
        {(classes.data ?? []).map((c) => (
          <button key={c.id} onClick={() => setClassId(c.id)} className={`rounded-full px-4 py-1.5 text-sm font-medium ${c.id === classId ? "bg-brand-600 text-white" : "bg-white text-slate-600 ring-1 ring-slate-200"}`}>Lớp {c.name}</button>
        ))}
        <span className="flex-1" />
        <div className="flex rounded-lg bg-white p-0.5 ring-1 ring-slate-200">
          <button className={`rounded-md px-3 py-1 text-sm ${tab === "luot" ? "bg-slate-100 font-semibold" : ""}`} onClick={() => setTab("luot")}>Lượt đọc</button>
          <button className={`rounded-md px-3 py-1 text-sm ${tab === "bai" ? "bg-slate-100 font-semibold" : ""}`} onClick={() => setTab("bai")}>Bài đọc</button>
        </div>
      </div>
      {tab === "luot" && classId && <ReadingAttemptList path={`/api/reading/classes/${classId}/attempts`} />}
      {tab === "bai" && <Passages grade={grade} />}
    </div>
  );
}

function Passages({ grade }: { grade: number }) {
  const all = useLoad(() => adultApi.get<Passage[]>("/api/reading/passages"));
  const { loading, reload } = all;
  const data = (all.data ?? []).filter((p) => p.gradeLevel === grade);
  const [creating, setCreating] = useState(false);
  if (loading) return <Loading />;
  return (
    <div className="space-y-3">
      <div className="flex justify-end"><button className="btn-primary" onClick={() => setCreating(true)}>+ Bài đọc mới</button></div>
      {!data?.length ? <Empty>Chưa có bài đọc cho khối {grade}.</Empty> : (
        <div className="grid gap-3 md:grid-cols-2">
          {data.map((p) => (
            <div key={p.id} className="card p-4">
              <div className="flex items-center gap-2">
                <h3 className="flex-1 font-semibold">{p.title}</h3>
                <span className="text-xs text-slate-500">{p.wordCount} tiếng{p.schoolId === null ? " · mẫu" : ""}</span>
              </div>
              <p className="mt-2 line-clamp-4 whitespace-pre-line text-sm text-slate-600">{p.body}</p>
              {p.schoolId !== null && (
                <div className="mt-2 text-right"><button className="btn-ghost text-red-600" onClick={async () => { if (confirm("Lưu trữ bài đọc này?")) { await adultApi.post(`/api/reading/passages/${p.id}/archive`).catch(() => {}); reload(); } }}>Lưu trữ</button></div>
              )}
            </div>
          ))}
        </div>
      )}
      {creating && <CreatePassage grade={grade} onClose={() => setCreating(false)} onDone={() => { setCreating(false); reload(); }} />}
    </div>
  );
}

function CreatePassage({ grade, onClose, onDone }: { grade: number; onClose: () => void; onDone: () => void }) {
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [err, setErr] = useState<string | null>(null);
  return (
    <Modal title="Bài đọc mới" onClose={onClose}>
      <form className="space-y-3" onSubmit={async (e) => {
        e.preventDefault(); setErr(null);
        try { await adultApi.post("/api/reading/passages", { title, body, gradeLevel: grade }); onDone(); } catch (x) { setErr(errorMessage(x)); }
      }}>
        <div><label className="label">Tiêu đề</label><input className="input" required maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} /></div>
        <div><label className="label">Nội dung (khối {grade}; nên 40–120 tiếng)</label><textarea className="input min-h-40" required maxLength={3000} value={body} onChange={(e) => setBody(e.target.value)} /></div>
        <p className="text-xs text-slate-500">{body.trim() ? body.trim().split(/\s+/).length : 0} tiếng</p>
        {err && <p className="text-sm text-red-600">{err}</p>}
        <div className="flex justify-end gap-2"><button type="button" className="btn-secondary" onClick={onClose}>Huỷ</button><button className="btn-primary">Lưu</button></div>
      </form>
    </Modal>
  );
}
