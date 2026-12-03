"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { avatar, QUESTION_TYPES } from "@/lib/constants";
import { dueLabel, fmtDateTime, score, toLocalInput } from "@/lib/format";
import QuestionPlayer from "@/components/questions/QuestionPlayer";
import { ErrorBox, Loading, Modal, PageHeader, Stat } from "@/components/adult/AdultShell";
import { HW_STATUS, type HomeworkDetail } from "@/components/adult/HomeworkTable";

export default function HomeworkDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const { data, error, loading, reload, setData } = useLoad(() => adultApi.get<HomeworkDetail>(`/api/homework/${id}`), [id]);
  const [extend, setExtend] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);

  async function act(path: string, body?: unknown) {
    try { setData(await adultApi.post<HomeworkDetail>(`/api/homework/${id}/${path}`, body)); setMsg(null); }
    catch (e) { setMsg(errorMessage(e)); }
  }
  async function remove() {
    if (!confirm("Xoá bài nháp này?")) return;
    try { await adultApi.del(`/api/homework/${id}`); router.replace("/giao-vien/bai-tap"); } catch (e) { setMsg(errorMessage(e)); }
  }

  if (loading) return <Loading />;
  if (error || !data) return <ErrorBox message={error ?? ""} onRetry={reload} />;
  const s = data.summary;
  const [label, color] = HW_STATUS[s.status] ?? [s.status, ""];

  return (
    <div className="space-y-6">
      <PageHeader title={s.title} back={{ href: "/giao-vien/bai-tap", label: "Bài tập" }}
        subtitle={<><span className={`chip ${color}`}>{label}</span> · Hạn {fmtDateTime(s.dueAt)} ({dueLabel(s.dueAt)}) · {s.maxAttempts} lần làm</>}
        actions={<>
          {s.status === "DRAFT" && <>
            <button className="btn-ghost text-red-600" onClick={remove}>Xoá</button>
            <Link href={`/giao-vien/bai-tap/${id}/sua`} className="btn-secondary">Sửa</Link>
            <button className="btn-primary" onClick={() => void act("assign")}>Giao bài</button>
          </>}
          {s.status !== "DRAFT" && <button className="btn-secondary" onClick={() => setExtend(true)}>Gia hạn</button>}
          {s.status === "ASSIGNED" && <button className="btn-secondary" onClick={() => confirm("Đóng bài? Học sinh sẽ không nộp được nữa.") && void act("close")}>Đóng bài</button>}
        </>} />
      {msg && <ErrorBox message={msg} />}
      {data.instructions && <p className="card p-4 text-sm">💬 {data.instructions}</p>}

      {s.status !== "DRAFT" && (
        <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
          <Stat label="Đã nộp" value={`${s.submittedCount}/${s.studentCount}`} />
          <Stat label="Điểm trung bình" value={s.averagePercent == null ? "—" : `${Math.round(s.averagePercent)}%`} />
          <Stat label="Chờ chấm" value={s.needsGradingCount} tone={s.needsGradingCount ? "text-amber-600" : ""} />
          <Stat label="Số câu" value={s.questionCount} />
        </div>
      )}

      {s.status !== "DRAFT" && (
        <section className="card overflow-x-auto">
          <h2 className="border-b border-slate-100 px-4 py-3 font-semibold">Học sinh</h2>
          <table className="w-full min-w-[640px]">
            <thead className="bg-slate-50"><tr><th className="th">Học sinh</th><th className="th">Trạng thái</th><th className="th">Điểm cao nhất</th><th className="th">Nộp lúc</th><th className="th"></th></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {data.students.map((r) => (
                <tr key={r.studentId} className="hover:bg-slate-50">
                  <td className="td font-medium">{avatar(r.avatar)} {r.givenName}</td>
                  <td className="td">
                    {r.attemptsUsed === 0 && !r.inProgress ? <span className="chip bg-slate-100 text-slate-600">Chưa làm</span>
                      : r.inProgress && r.attemptsUsed === 0 ? <span className="chip bg-sky-100 text-sky-800">Đang làm</span>
                      : <span className="chip bg-brand-100 text-brand-800">Đã nộp {r.attemptsUsed} lần</span>}
                    {r.needsGrading && <span className="chip ml-1 bg-amber-100 text-amber-800">Chờ chấm</span>}
                    {r.late && <span className="chip ml-1 bg-red-100 text-red-700">Muộn</span>}
                  </td>
                  <td className="td font-semibold">{score(r.bestScore, r.maxScore)}</td>
                  <td className="td text-slate-500">{fmtDateTime(r.lastSubmittedAt)}</td>
                  <td className="td text-right">{r.latestAttemptId && r.attemptsUsed > 0 && (
                    <Link href={`/giao-vien/bai-tap/${id}/cham/${r.latestAttemptId}`} className={r.needsGrading ? "btn-primary" : "btn-ghost"}>{r.needsGrading ? "Chấm bài" : "Xem bài"}</Link>
                  )}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      <section className="card">
        <h2 className="border-b border-slate-100 px-4 py-3 font-semibold">Câu hỏi ({data.items.length})</h2>
        <ol className="divide-y divide-slate-100">
          {data.items.map((it) => (
            <li key={it.question.id} className="p-4">
              <p className="mb-2 text-xs text-slate-500">Câu {it.position} · {Number(it.points)} điểm · {QUESTION_TYPES[it.question.type]} · {it.question.level ?? ""}
                {it.question.observedAttempts > 0 && <> · {Math.round((it.question.observedCorrect / it.question.observedAttempts) * 100)}% đúng (toàn hệ thống)</>}</p>
              <QuestionPlayer body={it.question.body} answer={null} variant="adult" disabled feedback={{ correct: null, solution: it.question.body }} />
            </li>
          ))}
        </ol>
      </section>

      {extend && <ExtendModal current={s.dueAt} onClose={() => setExtend(false)} onSave={(d) => { setExtend(false); void act("extend", { dueAt: d }); }} />}
    </div>
  );
}

function ExtendModal({ current, onClose, onSave }: { current: string | null; onClose: () => void; onSave: (iso: string) => void }) {
  const [v, setV] = useState(toLocalInput(current));
  return (
    <Modal title="Gia hạn nộp bài" onClose={onClose}>
      <label className="label">Hạn mới</label>
      <input type="datetime-local" className="input" value={v} onChange={(e) => setV(e.target.value)} />
      <div className="mt-4 flex justify-end gap-2"><button className="btn-secondary" onClick={onClose}>Huỷ</button><button className="btn-primary" disabled={!v} onClick={() => onSave(new Date(v).toISOString())}>Lưu</button></div>
    </Modal>
  );
}
