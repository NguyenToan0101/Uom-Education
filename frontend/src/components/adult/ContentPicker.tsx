"use client";

import { useEffect, useState } from "react";
import { adultApi } from "@/lib/api";
import type { SkillRef } from "@/lib/types";

export interface Textbook { id: string; subjectCode: string; bookSeriesCode: string; gradeLevel: number; volume: number; title: string }
export interface LessonNode { id: string; title: string; weekNo: number | null; skillIds: string[] }
export interface TopicNode { id: string; title: string; lessons: LessonNode[] }
export interface TextbookTree { textbook: Textbook; topics: TopicNode[]; skills: SkillRef[] }

export interface ContentSelection { tree: TextbookTree | null; lesson: LessonNode | null; topic: TopicNode | null }

/** Chọn Môn → Sách → Bài học. Bài học là đơn vị để lọc câu hỏi và để AI gợi ý câu hỏi. */
export default function ContentPicker({ grade, onChange, compact }: { grade?: number; onChange: (s: ContentSelection) => void; compact?: boolean }) {
  const [subjects, setSubjects] = useState<{ code: string; name: string }[]>([]);
  const [subject, setSubject] = useState("TOAN");
  const [g, setG] = useState(grade ?? 2);
  const [books, setBooks] = useState<Textbook[]>([]);
  const [bookId, setBookId] = useState("");
  const [tree, setTree] = useState<TextbookTree | null>(null);
  const [lessonId, setLessonId] = useState("");

  useEffect(() => { adultApi.get<{ code: string; name: string }[]>("/api/content/subjects").then(setSubjects).catch(() => {}); }, []);
  useEffect(() => { if (grade) setG(grade); }, [grade]);
  useEffect(() => {
    adultApi.get<Textbook[]>(`/api/content/textbooks?subject=${subject}&grade=${g}`).then((b) => {
      setBooks(b);
      setBookId(b[0]?.id ?? "");
    }).catch(() => setBooks([]));
  }, [subject, g]);
  useEffect(() => {
    setLessonId("");
    if (!bookId) { setTree(null); onChange({ tree: null, lesson: null, topic: null }); return; }
    adultApi.get<TextbookTree>(`/api/content/textbooks/${bookId}/tree`).then((t) => { setTree(t); onChange({ tree: t, lesson: null, topic: null }); }).catch(() => setTree(null));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [bookId]);

  function pickLesson(id: string) {
    setLessonId(id);
    const topic = tree?.topics.find((t) => t.lessons.some((l) => l.id === id)) ?? null;
    onChange({ tree, topic, lesson: topic?.lessons.find((l) => l.id === id) ?? null });
  }

  return (
    <div className={`grid gap-2 ${compact ? "sm:grid-cols-4" : "sm:grid-cols-2 lg:grid-cols-4"}`}>
      <select className="input" value={subject} onChange={(e) => setSubject(e.target.value)} aria-label="Môn">
        {(subjects.length ? subjects : [{ code: "TOAN", name: "Toán" }, { code: "TIENG_VIET", name: "Tiếng Việt" }]).map((s) => <option key={s.code} value={s.code}>{s.name}</option>)}
      </select>
      <select className="input" value={g} onChange={(e) => setG(Number(e.target.value))} aria-label="Lớp" disabled={!!grade}>
        {[1, 2, 3, 4, 5].map((x) => <option key={x} value={x}>Lớp {x}</option>)}
      </select>
      <select className="input" value={bookId} onChange={(e) => setBookId(e.target.value)} aria-label="Sách">
        {books.length === 0 && <option value="">(chưa có sách)</option>}
        {books.map((b) => <option key={b.id} value={b.id}>{b.title}</option>)}
      </select>
      <select className="input" value={lessonId} onChange={(e) => pickLesson(e.target.value)} aria-label="Bài học" disabled={!tree}>
        <option value="">Tất cả bài</option>
        {tree?.topics.map((t) => (
          <optgroup key={t.id} label={t.title}>
            {t.lessons.map((l) => <option key={l.id} value={l.id}>{l.weekNo ? `T${l.weekNo} · ` : ""}{l.title}</option>)}
          </optgroup>
        ))}
      </select>
    </div>
  );
}
