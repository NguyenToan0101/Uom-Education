"use client";

import { useState } from "react";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { fmtDateTime, pct } from "@/lib/format";
import { Empty, ErrorBox, Loading, Modal } from "./AdultShell";

interface Row {
  id: string; studentId?: string; givenName?: string; passageTitle: string; status: string; accuracy: number | null;
  wordsPerMinute: number | null; stars: number | null; hasAudio: boolean; createdAt: string; toneErrors?: number | null; missed?: number | null;
}
interface WordResult { text: string; status: "CORRECT" | "TONE" | "WRONG" | "MISSED"; heard: string | null }
interface AttemptView extends Row { result: { words: WordResult[]; transcript: string; tips: string[]; tone_errors: number; wrong: number; missed: number } | null }

const W: Record<WordResult["status"], string> = {
  CORRECT: "", TONE: "bg-amber-100 underline decoration-amber-500 decoration-wavy", WRONG: "bg-red-100 text-red-700 underline decoration-wavy", MISSED: "bg-slate-200 text-slate-500 line-through",
};

/** Danh sách lượt luyện đọc + xem chi tiết, nghe lại ghi âm (ghi âm tự xoá sau 7 ngày). */
export default function ReadingAttemptList({ path, showStudent = true }: { path: string; showStudent?: boolean }) {
  const { data, error, loading, reload } = useLoad(() => adultApi.get<Row[]>(path), [path]);
  const [open, setOpen] = useState<AttemptView | null>(null);
  const [audio, setAudio] = useState<string | null>(null);
  const [audioErr, setAudioErr] = useState<string | null>(null);

  async function show(id: string) {
    setAudio(null);
    setAudioErr(null);
    const a = await adultApi.get<AttemptView>(`/api/reading/attempts/${id}`);
    setOpen(a);
    if (a.hasAudio) {
      try {
        const blob = await adultApi.blob(`/api/reading/attempts/${id}/audio`);
        setAudio(URL.createObjectURL(blob));
      } catch {
        setAudioErr("Không tải được ghi âm.");
      }
    }
  }

  if (loading) return <Loading />;
  if (error) return <ErrorBox message={error} onRetry={reload} />;
  if (!data?.length) return <Empty>Chưa có lượt luyện đọc nào.</Empty>;

  return (
    <>
      <div className="card overflow-x-auto">
        <table className="w-full min-w-[640px]">
          <thead className="bg-slate-50"><tr>
            {showStudent && <th className="th">Học sinh</th>}<th className="th">Bài đọc</th><th className="th">Thời gian</th>
            <th className="th">Đúng</th><th className="th">Tiếng/phút</th><th className="th">Sao</th><th className="th"></th>
          </tr></thead>
          <tbody className="divide-y divide-slate-100">
            {data.map((r) => (
              <tr key={r.id} className="hover:bg-slate-50">
                {showStudent && <td className="td font-medium">{r.givenName}</td>}
                <td className="td">{r.passageTitle}</td>
                <td className="td text-slate-500">{fmtDateTime(r.createdAt)}</td>
                <td className="td">{r.status === "ASSESSED" ? pct(r.accuracy) : <span className="chip bg-red-100 text-red-700">{r.status === "FAILED" ? "Lỗi chấm" : "Đang chấm"}</span>}</td>
                <td className="td">{r.wordsPerMinute ?? "—"}</td>
                <td className="td">{"⭐".repeat(r.stars ?? 0)}</td>
                <td className="td text-right"><button className="btn-ghost" onClick={() => void show(r.id)}>Chi tiết {r.hasAudio ? "🔊" : ""}</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {open && (
        <Modal title={`${open.givenName ?? ""} – ${open.passageTitle}`} onClose={() => { if (audio) URL.revokeObjectURL(audio); setOpen(null); }} wide>
          {open.hasAudio ? (audio ? <audio controls src={audio} className="mb-4 w-full" /> : <p className="mb-4 text-sm text-slate-500">{audioErr ?? "Đang tải ghi âm…"}</p>)
            : <p className="mb-4 text-sm text-slate-500">Ghi âm đã được xoá theo chính sách lưu trữ 7 ngày.</p>}
          {open.result ? (
            <>
              <p className="text-lg leading-loose">
                {open.result.words.map((w, i) => <span key={i} className={`mx-0.5 rounded px-0.5 ${W[w.status]}`} title={w.heard ? `Nghe: "${w.heard}"` : undefined}>{w.text}</span>)}
              </p>
              <p className="mt-3 text-sm text-slate-600">Sai dấu: <b>{open.result.tone_errors}</b> · Đọc sai: <b>{open.result.wrong}</b> · Bỏ sót: <b>{open.result.missed}</b></p>
              <p className="mt-2 rounded-lg bg-slate-50 p-3 text-sm"><b>Máy nghe được:</b> {open.result.transcript || "(trống)"}</p>
              {open.result.tips.length > 0 && <ul className="mt-2 list-inside list-disc text-sm text-slate-600">{open.result.tips.map((t, i) => <li key={i}>{t}</li>)}</ul>}
            </>
          ) : <p className="text-sm text-slate-500">Chưa có kết quả chấm.</p>}
          <p className="mt-4 text-xs text-slate-400">Chấm tự động chỉ mang tính tham khảo – nhận dạng giọng nói có thể sai với giọng trẻ em hoặc phương ngữ.</p>
        </Modal>
      )}
    </>
  );
}
