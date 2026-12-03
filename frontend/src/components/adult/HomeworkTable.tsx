"use client";

import Link from "next/link";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { dueLabel, fmtDateTime } from "@/lib/format";
import { SUBJECTS } from "@/lib/constants";
import type { QuestionView } from "@/lib/types";
import { Empty, ErrorBox, Loading } from "./AdultShell";

export interface HomeworkSummary {
  id: string; classId: string; title: string; subjectCode: string | null; status: string; dueAt: string | null; maxAttempts: number;
  showAnswers: string; assignedAt: string | null; createdAt: string; questionCount: number; studentCount: number;
  submittedCount: number; averagePercent: number | null; needsGradingCount: number;
}

export interface StudentRow { studentId: string; givenName: string; avatar: string; attemptsUsed: number; bestScore: number | null; maxScore: number | null; lastSubmittedAt: string | null; needsGrading: boolean; inProgress: boolean; latestAttemptId: string | null; late: boolean }
export interface HomeworkDetail { summary: HomeworkSummary; instructions: string | null; items: { position: number; points: number; question: QuestionView }[]; students: StudentRow[] }

export const HW_STATUS: Record<string, [string, string]> = {
  DRAFT: ["Nháp", "bg-slate-100 text-slate-700"],
  ASSIGNED: ["Đã giao", "bg-brand-100 text-brand-800"],
  CLOSED: ["Đã đóng", "bg-slate-200 text-slate-600"],
};

export default function HomeworkTable({ classId }: { classId: string }) {
  const { data, error, loading, reload } = useLoad(() => adultApi.get<HomeworkSummary[]>(`/api/homework?classId=${classId}`), [classId]);
  if (loading) return <Loading />;
  if (error) return <ErrorBox message={error} onRetry={reload} />;
  if (!data?.length) return <Empty>Lớp chưa có bài tập. <Link href={`/giao-vien/bai-tap/moi?classId=${classId}`} className="text-brand-700 underline">Giao bài đầu tiên</Link></Empty>;
  return (
    <div className="card overflow-x-auto">
      <table className="w-full min-w-[760px]">
        <thead className="bg-slate-50"><tr>
          <th className="th">Bài tập</th><th className="th">Trạng thái</th><th className="th">Hạn nộp</th><th className="th">Đã nộp</th>
          <th className="th">Điểm TB</th><th className="th">Chờ chấm</th>
        </tr></thead>
        <tbody className="divide-y divide-slate-100">
          {data.map((h) => {
            const [l, c] = HW_STATUS[h.status] ?? [h.status, "bg-slate-100"];
            return (
              <tr key={h.id} className="hover:bg-slate-50">
                <td className="td">
                  <Link href={`/giao-vien/bai-tap/${h.id}`} className="font-medium text-brand-700 hover:underline">{h.title}</Link>
                  <span className="block text-xs text-slate-400">{h.subjectCode ? SUBJECTS[h.subjectCode] ?? h.subjectCode : ""} · {h.questionCount} câu</span>
                </td>
                <td className="td"><span className={`chip ${c}`}>{l}</span></td>
                <td className="td">{h.dueAt ? <>{fmtDateTime(h.dueAt)}<span className="block text-xs text-slate-400">{dueLabel(h.dueAt)}</span></> : "—"}</td>
                <td className="td">{h.status === "DRAFT" ? "—" : `${h.submittedCount}/${h.studentCount}`}</td>
                <td className="td">{h.averagePercent == null ? "—" : `${Math.round(h.averagePercent)}%`}</td>
                <td className="td">{h.needsGradingCount > 0 ? <span className="chip bg-amber-100 text-amber-800">{h.needsGradingCount}</span> : "—"}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
