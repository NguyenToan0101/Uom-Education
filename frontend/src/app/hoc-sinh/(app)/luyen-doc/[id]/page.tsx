"use client";

import { useParams } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { ApiError, errorMessage, studentApi } from "@/lib/api";
import { speak, useLoad } from "@/lib/hooks";
import { Celebrate, KidError, KidLoading, Stars, useStudent } from "@/components/kid/KidShell";

interface PassageView { id: string; title: string; body: string; gradeLevel: number }
interface WordResult { text: string; status: "CORRECT" | "TONE" | "WRONG" | "MISSED"; heard: string | null }
interface ReadingResult {
  words: WordResult[]; transcript: string; correct: number; tone_errors: number; wrong: number; missed: number;
  accuracy: number; words_per_minute: number | null; stars: number; tips: string[];
}
interface AttemptView { id: string; status: string; stars: number | null; result: ReadingResult | null }

const WORD_STYLE: Record<WordResult["status"], string> = {
  CORRECT: "bg-brand-100 text-brand-800",
  TONE: "bg-sun-200 text-amber-900 underline decoration-wavy decoration-amber-500",
  WRONG: "bg-berry-100 text-berry-500 underline decoration-wavy",
  MISSED: "bg-slate-200 text-slate-500 line-through",
};

const MAX_SECONDS = 180;

function pickMime(): string | undefined {
  if (typeof MediaRecorder === "undefined") return undefined;
  return ["audio/webm;codecs=opus", "audio/webm", "audio/mp4", "audio/ogg"].find((t) => MediaRecorder.isTypeSupported(t));
}

export default function ReadAloud() {
  const { id } = useParams<{ id: string }>();
  const { refreshRewards } = useStudent();
  const passage = useLoad(() => studentApi.get<PassageView>(`/api/student/reading/passages/${id}`), [id]);
  const [phase, setPhase] = useState<"idle" | "recording" | "uploading" | "done">("idle");
  const [seconds, setSeconds] = useState(0);
  const [result, setResult] = useState<AttemptView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const recorder = useRef<MediaRecorder | null>(null);
  const chunks = useRef<Blob[]>([]);
  const startedAt = useRef(0);
  const timer = useRef<number | null>(null);

  useEffect(() => () => {
    if (timer.current) window.clearInterval(timer.current);
    recorder.current?.stream.getTracks().forEach((t) => t.stop());
  }, []);

  async function startRec() {
    setError(null);
    setResult(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setError("Trình duyệt này chưa hỗ trợ ghi âm. Con nhờ bố mẹ mở bằng Chrome hoặc Safari nhé.");
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } });
      const mime = pickMime();
      const rec = new MediaRecorder(stream, mime ? { mimeType: mime } : undefined);
      chunks.current = [];
      rec.ondataavailable = (e) => e.data.size > 0 && chunks.current.push(e.data);
      rec.onstop = () => void upload(rec.mimeType || mime || "audio/webm");
      recorder.current = rec;
      rec.start();
      startedAt.current = Date.now();
      setSeconds(0);
      setPhase("recording");
      timer.current = window.setInterval(() => {
        const s = Math.round((Date.now() - startedAt.current) / 1000);
        setSeconds(s);
        if (s >= MAX_SECONDS) stopRec();
      }, 500);
    } catch {
      setError("Con cần cho phép dùng micro để luyện đọc nhé 🎤");
    }
  }

  function stopRec() {
    if (timer.current) window.clearInterval(timer.current);
    const rec = recorder.current;
    if (rec && rec.state !== "inactive") {
      rec.stop();
      rec.stream.getTracks().forEach((t) => t.stop());
    }
  }

  async function upload(mime: string) {
    const durationMs = Date.now() - startedAt.current;
    if (durationMs < 1500) {
      setPhase("idle");
      setError("Con đọc ngắn quá, thử đọc cả bài nhé!");
      return;
    }
    setPhase("uploading");
    const ext = mime.includes("mp4") ? "m4a" : mime.includes("ogg") ? "ogg" : "webm";
    const form = new FormData();
    form.append("audio", new Blob(chunks.current, { type: mime.split(";")[0] }), `doc.${ext}`);
    form.append("durationMs", String(durationMs));
    try {
      const r = await studentApi.post<AttemptView>(`/api/student/reading/passages/${id}/attempts`, form);
      setResult(r);
      setPhase("done");
      refreshRewards();
    } catch (e) {
      setPhase("idle");
      setError(e instanceof ApiError && e.code === "CONSENT_REQUIRED"
        ? "Bố mẹ cần đồng ý cho con dùng tính năng luyện đọc bằng giọng nói. Con nhờ bố mẹ vào trang Phụ huynh nhé!"
        : errorMessage(e));
    }
  }

  if (passage.loading) return <KidLoading />;
  if (passage.error || !passage.data) return <KidError message={passage.error ?? ""} />;
  const p = passage.data;
  const r = result?.result;

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <Celebrate show={(r?.stars ?? 0) >= 3} />
      <div className="kid-card">
        <div className="mb-3 flex items-center gap-3">
          <h1 className="flex-1 text-3xl font-extrabold">{p.title}</h1>
          <button onClick={() => speak(p.body)} className="kid-btn-ghost min-h-[48px] text-lg" disabled={phase === "recording"}>🔊 Nghe mẫu</button>
        </div>
        {r ? (
          <p className="text-3xl leading-[2.2]">
            {r.words.map((w, i) => (
              <span key={i} className={`mx-0.5 rounded-lg px-1 ${WORD_STYLE[w.status]}`} title={w.heard ? `Ươm nghe: "${w.heard}"` : undefined}>{w.text}</span>
            ))}
          </p>
        ) : (
          <p className={`whitespace-pre-line text-3xl leading-[1.8] ${phase === "recording" ? "rounded-2xl bg-sun-100 p-3" : ""}`}>{p.body}</p>
        )}
      </div>

      {phase !== "done" && (
        <div className="flex flex-col items-center gap-3">
          {phase === "recording" ? (
            <>
              <button onClick={stopRec} className="grid h-28 w-28 animate-pulse place-items-center rounded-full bg-berry-500 text-5xl text-white shadow-pop">⏹</button>
              <p className="text-2xl font-bold">Đang nghe con đọc… {seconds}s</p>
              <p className="text-lg text-slate-500">Đọc xong bấm nút đỏ nhé</p>
            </>
          ) : phase === "uploading" ? (
            <p className="text-2xl font-bold"><span className="inline-block animate-floaty text-5xl">👂</span> Ươm đang nghe lại…</p>
          ) : (
            <>
              <button onClick={startRec} className="grid h-28 w-28 place-items-center rounded-full bg-brand-500 text-5xl text-white shadow-pop active:translate-y-1">🎤</button>
              <p className="text-2xl font-bold">Bấm micro rồi đọc to bài nhé</p>
            </>
          )}
        </div>
      )}

      {error && <p className="rounded-2xl bg-berry-100 p-4 text-center text-xl font-bold text-berry-500">{error}</p>}

      {result && r && (
        <div className="kid-card animate-pop text-center">
          <Stars n={r.stars} size="text-6xl" />
          <p className="mt-2 text-3xl font-extrabold">
            {r.stars >= 3 ? "Con đọc hay quá!" : r.stars === 2 ? "Con đọc tốt lắm!" : r.stars === 1 ? "Cố lên, đọc lại lần nữa nhé!" : "Mình thử lại nào!"}
          </p>
          <div className="mt-4 grid grid-cols-3 gap-3 text-lg">
            <div className="rounded-2xl bg-brand-50 p-2"><b className="block text-3xl">{Math.round(r.accuracy * 100)}%</b>đọc đúng</div>
            <div className="rounded-2xl bg-sun-100 p-2"><b className="block text-3xl">{r.tone_errors}</b>sai dấu</div>
            <div className="rounded-2xl bg-sky2-100 p-2"><b className="block text-3xl">{r.words_per_minute ? Math.round(r.words_per_minute) : "—"}</b>tiếng/phút</div>
          </div>
          {r.tips.length > 0 && <ul className="mt-4 space-y-1 text-left text-xl">{r.tips.map((t, i) => <li key={i}>💡 {t}</li>)}</ul>}
          <div className="mt-3 flex flex-wrap justify-center gap-2 text-base">
            <span className="chip bg-brand-100 text-brand-800">đúng</span>
            <span className="chip bg-sun-200 text-amber-900">sai dấu thanh</span>
            <span className="chip bg-berry-100 text-berry-500">đọc sai</span>
            <span className="chip bg-slate-200 text-slate-600">bỏ sót</span>
          </div>
          <button className="kid-btn-sun mt-5" onClick={() => { setPhase("idle"); setResult(null); }}>Đọc lại 🔁</button>
        </div>
      )}
    </div>
  );
}
