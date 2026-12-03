"use client";

import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import ContentPicker, { type ContentSelection } from "@/components/adult/ContentPicker";
import { PageHeader, useAdult } from "@/components/adult/AdultShell";

const SAMPLE = `{
  "subjectCode": "TOAN",
  "bookSeriesCode": "KNTT",
  "gradeLevel": 3,
  "volume": 1,
  "title": "Toán 3 – Tập 1 (Kết nối tri thức)",
  "skills": [
    { "code": "TOAN.3.PT.01", "strand": "Số và phép tính", "description": "Thuộc bảng nhân 6, 7, 8, 9" }
  ],
  "topics": [
    { "title": "Bảng nhân, bảng chia", "lessons": [
      { "title": "Bảng nhân 6, bảng chia 6", "weekNo": 3, "skillCodes": ["TOAN.3.PT.01"] }
    ] }
  ]
}`;

interface ImportReport { textbookId: string; skillsCreated: number; skillsUpdated: number; topicsCreated: number; lessonsCreated: number; warnings?: string[] }

export default function ContentAdmin() {
  const me = useAdult();
  const sys = me.roles.includes("SYSTEM_ADMIN");
  const [text, setText] = useState(SAMPLE);
  const [res, setRes] = useState<ImportReport | null>(null);
  const [err, setErr] = useState<string | null>(null);
  const [sel, setSel] = useState<ContentSelection>({ tree: null, lesson: null, topic: null });

  return (
    <div className="space-y-6">
      <PageHeader title="Nội dung chương trình" subtitle="Cây nội dung theo CT GDPT 2018: Môn → Sách → Chủ đề → Bài học → Kỹ năng (yêu cầu cần đạt)." />
      <section className="card space-y-3 p-4">
        <h2 className="font-semibold">Xem cây nội dung</h2>
        <ContentPicker onChange={setSel} />
        {sel.tree && (
          <div className="grid gap-4 lg:grid-cols-2">
            <div>
              <h3 className="mb-1 text-sm font-semibold text-slate-500">Chủ đề & bài học</h3>
              <ul className="space-y-2 text-sm">
                {sel.tree.topics.map((t) => (
                  <li key={t.id}><b>{t.title}</b>
                    <ul className="ml-4 list-disc text-slate-600">{t.lessons.map((l) => <li key={l.id}>{l.weekNo ? `Tuần ${l.weekNo}: ` : ""}{l.title}</li>)}</ul>
                  </li>
                ))}
              </ul>
            </div>
            <div>
              <h3 className="mb-1 text-sm font-semibold text-slate-500">Kỹ năng ({sel.tree.skills.length})</h3>
              <ul className="space-y-1 text-sm">{sel.tree.skills.map((s) => <li key={s.id}><code className="text-xs text-slate-500">{s.code}</code> {s.description}</li>)}</ul>
            </div>
          </div>
        )}
      </section>

      {sys ? (
        <section className="card space-y-3 p-4">
          <h2 className="font-semibold">Nhập / cập nhật sách (JSON)</h2>
          <p className="text-sm text-slate-600">Nhập lại cùng (môn, bộ sách, lớp, tập) sẽ cập nhật: kỹ năng theo mã, chủ đề và bài học theo tên. Không xoá dữ liệu cũ.</p>
          <textarea className="input min-h-72 font-mono text-xs" value={text} onChange={(e) => setText(e.target.value)} />
          <div className="flex items-center gap-3">
            <label className="cursor-pointer text-sm text-brand-700 hover:underline">Chọn tệp .json<input type="file" accept=".json" className="hidden" onChange={async (e) => { const f = e.target.files?.[0]; if (f) setText(await f.text()); }} /></label>
            <span className="flex-1" />
            <button className="btn-primary" onClick={async () => {
              setErr(null); setRes(null);
              let body: unknown;
              try { body = JSON.parse(text); } catch { setErr("JSON không hợp lệ."); return; }
              try { setRes(await adultApi.post<ImportReport>("/api/admin/content/import", body)); } catch (e) { setErr(errorMessage(e)); }
            }}>Nhập</button>
          </div>
          {err && <p className="rounded bg-red-50 p-2 text-sm text-red-700">{err}</p>}
          {res && <pre className="overflow-x-auto rounded bg-slate-50 p-3 text-xs">{JSON.stringify(res, null, 2)}</pre>}
        </section>
      ) : (
        <p className="text-sm text-slate-500">Việc nhập sách và kỹ năng do quản trị hệ thống thực hiện. Câu hỏi riêng của trường: vào <b>Ngân hàng câu hỏi</b> (khu giáo viên) → Nhập JSON.</p>
      )}
    </div>
  );
}
