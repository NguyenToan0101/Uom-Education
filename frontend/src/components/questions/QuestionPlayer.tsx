"use client";

import { Fragment, useMemo, useState } from "react";
import type { Answer, Choice, QuestionBody } from "@/lib/types";
import { speak } from "@/lib/hooks";

export interface Feedback {
  correct: boolean | null;
  parts?: Record<string, boolean>;
  /** Đề kèm đáp án – có thì hiển thị đáp án đúng. */
  solution?: QuestionBody | null;
}

interface Props {
  body: QuestionBody;
  answer: Answer | null | undefined;
  onChange?: (a: Answer) => void;
  disabled?: boolean;
  feedback?: Feedback | null;
  /** kid: chữ to, nút to (học sinh); adult: gọn (giáo viên xem trước / xem bài làm). */
  variant?: "kid" | "adult";
}

const PAIR_COLORS = ["bg-sky2-300", "bg-berry-300", "bg-sun-300", "bg-brand-300", "bg-purple-300", "bg-orange-300"];

export default function QuestionPlayer({ body, answer, onChange, disabled, feedback, variant = "kid" }: Props) {
  const kid = variant === "kid";
  const locked = disabled || !!feedback;
  const set = (a: Answer) => !locked && onChange?.(a);

  return (
    <div className={kid ? "font-kid" : "font-adult"}>
      {body.type !== "FILL_BLANK" && (
        <div className="mb-4 flex items-start gap-3">
          <p className={`flex-1 whitespace-pre-line ${kid ? "text-2xl font-semibold leading-snug" : "text-base font-medium"}`}>
            {body.stem}
          </p>
          {kid && <SpeakButton text={body.stem} />}
        </div>
      )}
      {body.type === "SINGLE_CHOICE" && (
        <Options kid={kid} options={body.options} multi={false}
          selected={answer?.type === "SINGLE_CHOICE" && answer.optionId ? [answer.optionId] : []}
          correct={feedback?.solution?.type === "SINGLE_CHOICE" && feedback.solution.correctOptionId ? [feedback.solution.correctOptionId] : null}
          showResult={!!feedback}
          onToggle={(id) => set({ type: "SINGLE_CHOICE", optionId: id })} />
      )}
      {body.type === "MULTIPLE_CHOICE" && (
        <>
          <p className={`mb-2 ${kid ? "text-lg" : "text-sm"} text-slate-500`}>Chọn tất cả đáp án đúng</p>
          <Options kid={kid} options={body.options} multi
            selected={answer?.type === "MULTIPLE_CHOICE" ? answer.optionIds : []}
            correct={feedback?.solution?.type === "MULTIPLE_CHOICE" ? feedback.solution.correctOptionIds ?? null : null}
            showResult={!!feedback}
            onToggle={(id) => {
              const cur = answer?.type === "MULTIPLE_CHOICE" ? answer.optionIds : [];
              set({ type: "MULTIPLE_CHOICE", optionIds: cur.includes(id) ? cur.filter((x) => x !== id) : [...cur, id] });
            }} />
        </>
      )}
      {body.type === "TRUE_FALSE" && (
        <TrueFalse kid={kid} body={body} answer={answer} feedback={feedback} onChange={set} />
      )}
      {body.type === "MATCHING" && <Matching kid={kid} body={body} answer={answer} feedback={feedback} onChange={set} locked={locked} />}
      {body.type === "ORDERING" && <Ordering kid={kid} body={body} answer={answer} feedback={feedback} onChange={set} locked={locked} />}
      {body.type === "FILL_BLANK" && <FillBlank kid={kid} body={body} answer={answer} feedback={feedback} onChange={set} locked={locked} />}
      {(body.type === "SHORT_ANSWER" || body.type === "ESSAY") && (
        <div>
          <textarea
            className={`w-full rounded-2xl border-2 border-slate-200 bg-white p-4 outline-none focus:border-brand-400 ${kid ? "min-h-40 text-xl" : "min-h-24 text-sm"}`}
            placeholder={kid ? "Con viết câu trả lời ở đây nhé…" : "Câu trả lời"}
            disabled={locked}
            value={answer && "text" in answer ? answer.text : ""}
            onChange={(e) => set({ type: body.type, text: e.target.value })}
          />
          {feedback && feedback.correct === null && (
            <p className={`mt-2 ${kid ? "text-lg" : "text-sm"} text-amber-700`}>⏳ Thầy cô sẽ chấm câu này.</p>
          )}
          {feedback?.solution && "sampleAnswer" in feedback.solution && feedback.solution.sampleAnswer && (
            <p className={`mt-2 rounded-xl bg-brand-50 p-3 ${kid ? "text-lg" : "text-sm"}`}>
              <b>Gợi ý đáp án:</b> {feedback.solution.sampleAnswer}
            </p>
          )}
        </div>
      )}
    </div>
  );
}

function SpeakButton({ text }: { text: string }) {
  return (
    <button type="button" onClick={() => speak(text)} aria-label="Đọc đề"
      className="no-print grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-sky2-100 text-2xl hover:bg-sky2-300">
      🔊
    </button>
  );
}

function Options({ kid, options, multi, selected, correct, showResult, onToggle }: {
  kid: boolean; options: Choice[]; multi: boolean; selected: string[]; correct: string[] | null; showResult: boolean;
  onToggle: (id: string) => void;
}) {
  return (
    <div className={`grid gap-3 ${options.length > 3 && kid ? "sm:grid-cols-2" : ""}`}>
      {options.map((o, i) => {
        const isSel = selected.includes(o.id);
        const isRight = correct?.includes(o.id);
        let tone = isSel ? "border-brand-500 bg-brand-50" : "border-slate-200 bg-white hover:border-brand-300";
        if (showResult && correct) {
          if (isRight) tone = "border-brand-500 bg-brand-100";
          else if (isSel) tone = "border-berry-500 bg-berry-100";
        } else if (showResult && isSel) tone = "border-slate-400 bg-slate-50";
        return (
          <button key={o.id} type="button" onClick={() => onToggle(o.id)} aria-pressed={isSel}
            className={`flex items-center gap-3 rounded-2xl border-2 text-left transition ${tone} ${kid ? "min-h-[64px] px-4 py-3 text-2xl" : "px-3 py-2 text-sm"}`}>
            <span className={`grid shrink-0 place-items-center rounded-full font-bold ${kid ? "h-10 w-10 text-lg" : "h-6 w-6 text-xs"} ${isSel ? "bg-brand-500 text-white" : "bg-slate-100 text-slate-600"} ${multi ? "rounded-lg" : ""}`}>
              {multi ? (isSel ? "✓" : "") : String.fromCharCode(65 + i)}
            </span>
            <span className="flex-1">{o.text}</span>
            {showResult && correct && isRight && <span aria-label="đáp án đúng">✅</span>}
            {showResult && correct && isSel && !isRight && <span aria-label="sai">❌</span>}
          </button>
        );
      })}
    </div>
  );
}

function TrueFalse({ kid, body, answer, feedback, onChange }: {
  kid: boolean; body: Extract<QuestionBody, { type: "TRUE_FALSE" }>; answer: Answer | null | undefined;
  feedback?: Feedback | null; onChange: (a: Answer) => void;
}) {
  const values = answer?.type === "TRUE_FALSE" ? answer.values : {};
  const sol = feedback?.solution?.type === "TRUE_FALSE" ? feedback.solution.statements : null;
  return (
    <div className="space-y-3">
      {body.statements.map((s) => {
        const v = values[s.id];
        const part = feedback?.parts?.[s.id];
        const right = sol?.find((x) => x.id === s.id)?.answer;
        return (
          <div key={s.id} className={`flex flex-wrap items-center gap-3 rounded-2xl border-2 p-3 ${feedback ? (part ? "border-brand-400 bg-brand-50" : "border-berry-300 bg-berry-100/40") : "border-slate-200 bg-white"}`}>
            <span className={`flex-1 ${kid ? "text-2xl" : "text-sm"}`}>{s.text}</span>
            {[true, false].map((val) => (
              <button key={String(val)} type="button" aria-pressed={v === val}
                onClick={() => onChange({ type: "TRUE_FALSE", values: { ...values, [s.id]: val } })}
                className={`rounded-xl border-2 font-bold ${kid ? "h-14 w-16 text-2xl" : "h-8 w-10 text-sm"} ${v === val ? (val ? "border-brand-500 bg-brand-500 text-white" : "border-berry-500 bg-berry-500 text-white") : "border-slate-200 bg-white"}`}>
                {val ? "Đ" : "S"}
              </button>
            ))}
            {feedback && right != null && !part && <span className={kid ? "text-lg" : "text-xs"}>→ {right ? "Đúng" : "Sai"}</span>}
          </div>
        );
      })}
    </div>
  );
}

function Matching({ kid, body, answer, feedback, onChange, locked }: {
  kid: boolean; body: Extract<QuestionBody, { type: "MATCHING" }>; answer: Answer | null | undefined;
  feedback?: Feedback | null; onChange: (a: Answer) => void; locked: boolean;
}) {
  const pairs = answer?.type === "MATCHING" ? answer.pairs : {};
  const [active, setActive] = useState<string | null>(null);
  const colorOf = (leftId: string) => PAIR_COLORS[body.left.findIndex((l) => l.id === leftId) % PAIR_COLORS.length];
  const leftOfRight = (rightId: string) => Object.entries(pairs).find(([, r]) => r === rightId)?.[0];
  const sol = feedback?.solution?.type === "MATCHING" ? feedback.solution.pairs : null;
  const size = kid ? "min-h-[60px] text-xl px-4" : "min-h-[36px] text-sm px-3";

  return (
    <div>
      {!locked && <p className={`mb-2 text-slate-500 ${kid ? "text-lg" : "text-sm"}`}>Chạm một ô bên trái, rồi chạm ô bên phải để nối.</p>}
      <div className="grid grid-cols-2 gap-4">
        <div className="space-y-3">
          {body.left.map((l, i) => {
            const paired = pairs[l.id];
            const part = feedback?.parts?.[l.id];
            return (
              <button key={l.id} type="button" disabled={locked}
                onClick={() => {
                  if (paired) {
                    const { [l.id]: _, ...rest } = pairs;
                    onChange({ type: "MATCHING", pairs: rest });
                    setActive(l.id);
                  } else setActive(active === l.id ? null : l.id);
                }}
                className={`flex w-full items-center gap-2 rounded-2xl border-2 py-2 text-left ${size} ${active === l.id ? "border-brand-500 ring-4 ring-brand-100" : "border-slate-200"} ${paired ? colorOf(l.id) + "/60" : "bg-white"}`}>
                <span className={`grid h-7 w-7 shrink-0 place-items-center rounded-full text-sm font-bold ${colorOf(l.id)}`}>{i + 1}</span>
                <span className="flex-1">{l.text}</span>
                {feedback && (part ? "✅" : "❌")}
              </button>
            );
          })}
        </div>
        <div className="space-y-3">
          {body.right.map((r) => {
            const owner = leftOfRight(r.id);
            return (
              <button key={r.id} type="button" disabled={locked}
                onClick={() => {
                  if (!active) return;
                  const next = Object.fromEntries(Object.entries(pairs).filter(([, v]) => v !== r.id));
                  next[active] = r.id;
                  onChange({ type: "MATCHING", pairs: next });
                  setActive(null);
                }}
                className={`flex w-full items-center gap-2 rounded-2xl border-2 border-slate-200 py-2 text-left ${size} ${owner ? colorOf(owner) + "/60" : "bg-white"} ${active && !locked ? "hover:border-brand-400" : ""}`}>
                {owner && <span className={`grid h-7 w-7 shrink-0 place-items-center rounded-full text-sm font-bold ${colorOf(owner)}`}>{body.left.findIndex((l) => l.id === owner) + 1}</span>}
                <span className="flex-1">{r.text}</span>
              </button>
            );
          })}
        </div>
      </div>
      {sol && feedback && feedback.correct === false && (
        <div className={`mt-3 rounded-xl bg-brand-50 p-3 ${kid ? "text-lg" : "text-sm"}`}>
          <b>Đáp án:</b>{" "}
          {body.left.map((l) => `${l.text} – ${body.right.find((r) => r.id === sol[l.id])?.text ?? "?"}`).join("; ")}
        </div>
      )}
    </div>
  );
}

function Ordering({ kid, body, answer, feedback, onChange, locked }: {
  kid: boolean; body: Extract<QuestionBody, { type: "ORDERING" }>; answer: Answer | null | undefined;
  feedback?: Feedback | null; onChange: (a: Answer) => void; locked: boolean;
}) {
  const order = answer?.type === "ORDERING" && answer.order.length === body.items.length ? answer.order : body.items.map((i) => i.id);
  const byId = useMemo(() => Object.fromEntries(body.items.map((i) => [i.id, i])), [body.items]);
  const move = (idx: number, d: number) => {
    const j = idx + d;
    if (j < 0 || j >= order.length) return;
    const next = [...order];
    [next[idx], next[j]] = [next[j], next[idx]];
    onChange({ type: "ORDERING", order: next });
  };
  const sol = feedback?.solution?.type === "ORDERING" ? feedback.solution.correctOrder : null;
  return (
    <div>
      {!locked && <p className={`mb-2 text-slate-500 ${kid ? "text-lg" : "text-sm"}`}>Dùng mũi tên để đổi chỗ.</p>}
      <ol className="space-y-2">
        {order.map((id, idx) => {
          const part = sol ? sol[idx] === id : feedback?.parts?.[sol?.[idx] ?? ""];
          return (
            <li key={id} className={`flex items-center gap-3 rounded-2xl border-2 bg-white p-2 ${feedback ? (part ? "border-brand-400" : "border-berry-300") : "border-slate-200"}`}>
              <span className={`grid shrink-0 place-items-center rounded-full bg-sun-200 font-bold ${kid ? "h-10 w-10 text-xl" : "h-6 w-6 text-xs"}`}>{idx + 1}</span>
              <span className={`flex-1 ${kid ? "text-2xl" : "text-sm"}`}>{byId[id]?.text}</span>
              {!locked && (
                <span className="flex gap-1">
                  <button type="button" onClick={() => move(idx, -1)} disabled={idx === 0} aria-label="Lên"
                    className={`rounded-xl bg-slate-100 font-bold disabled:opacity-30 ${kid ? "h-12 w-12 text-2xl" : "h-7 w-7"}`}>▲</button>
                  <button type="button" onClick={() => move(idx, 1)} disabled={idx === order.length - 1} aria-label="Xuống"
                    className={`rounded-xl bg-slate-100 font-bold disabled:opacity-30 ${kid ? "h-12 w-12 text-2xl" : "h-7 w-7"}`}>▼</button>
                </span>
              )}
            </li>
          );
        })}
      </ol>
      {sol && feedback?.correct === false && (
        <p className={`mt-3 rounded-xl bg-brand-50 p-3 ${kid ? "text-lg" : "text-sm"}`}>
          <b>Thứ tự đúng:</b> {sol.map((id) => byId[id]?.text).join(" → ")}
        </p>
      )}
    </div>
  );
}

function FillBlank({ kid, body, answer, feedback, onChange, locked }: {
  kid: boolean; body: Extract<QuestionBody, { type: "FILL_BLANK" }>; answer: Answer | null | undefined;
  feedback?: Feedback | null; onChange: (a: Answer) => void; locked: boolean;
}) {
  const values = answer?.type === "FILL_BLANK" ? answer.values : {};
  const parts = body.stem.split(/(\{\{\w+\}\})/g);
  const numeric = /[0-9]\s*[+\-−×x:=]|=\s*\{\{/.test(body.stem);
  const sol = feedback?.solution?.type === "FILL_BLANK" ? feedback.solution.blanks : null;
  return (
    <div className="flex items-start gap-3">
      <p className={`flex-1 leading-[2.4] ${kid ? "text-2xl font-semibold" : "text-base"}`}>
        {parts.map((p, i) => {
          const m = p.match(/^\{\{(\w+)\}\}$/);
          if (!m) return <Fragment key={i}>{p}</Fragment>;
          const id = m[1];
          const ok = feedback?.parts?.[id];
          return (
            <span key={i} className="inline-flex items-center gap-1 align-middle">
              <input
                aria-label={`Chỗ trống ${id}`}
                disabled={locked}
                inputMode={numeric ? "decimal" : "text"}
                autoComplete="off"
                value={values[id] ?? ""}
                onChange={(e) => onChange({ type: "FILL_BLANK", values: { ...values, [id]: e.target.value } })}
                className={`mx-1 rounded-xl border-2 text-center outline-none focus:border-brand-500 ${kid ? "h-14 w-28 text-2xl" : "h-8 w-20 text-sm"} ${feedback ? (ok ? "border-brand-500 bg-brand-50" : "border-berry-500 bg-berry-100") : "border-slate-300 bg-white"}`}
              />
              {feedback && !ok && sol?.[id]?.[0] && <span className={`text-brand-700 ${kid ? "text-lg" : "text-xs"}`}>({sol[id][0]})</span>}
            </span>
          );
        })}
      </p>
      {kid && <SpeakButton text={body.stem} />}
    </div>
  );
}

/** Câu đã được trả lời đủ để gửi chưa (để bật nút "Trả lời"). */
export function isAnswered(body: QuestionBody, a: Answer | null | undefined): boolean {
  if (!a) return false;
  switch (a.type) {
    case "SINGLE_CHOICE": return !!a.optionId;
    case "MULTIPLE_CHOICE": return a.optionIds.length > 0;
    case "TRUE_FALSE": return body.type === "TRUE_FALSE" && body.statements.every((s) => a.values[s.id] !== undefined);
    case "MATCHING": return body.type === "MATCHING" && body.left.every((l) => a.pairs[l.id]);
    case "ORDERING": return true;
    case "FILL_BLANK": return Object.values(a.values).some((v) => v.trim() !== "");
    default: return "text" in a && a.text.trim() !== "";
  }
}

/** Câu sắp xếp: chưa chạm vẫn có thứ tự mặc định → tạo câu trả lời ban đầu để không bị tính là bỏ trống. */
export function defaultAnswer(body: QuestionBody): Answer | null {
  if (body.type === "ORDERING") return { type: "ORDERING", order: body.items.map((i) => i.id) };
  return null;
}
