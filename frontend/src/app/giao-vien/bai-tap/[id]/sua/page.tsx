"use client";

import { useParams } from "next/navigation";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import HomeworkComposer from "@/components/adult/HomeworkComposer";
import { ErrorBox, Loading, PageHeader } from "@/components/adult/AdultShell";
import type { HomeworkDetail } from "@/components/adult/HomeworkTable";

export default function EditHomework() {
  const { id } = useParams<{ id: string }>();
  const { data, error, loading } = useLoad(() => adultApi.get<HomeworkDetail>(`/api/homework/${id}`), [id]);
  if (loading) return <Loading />;
  if (error || !data) return <ErrorBox message={error ?? ""} />;
  if (data.summary.status !== "DRAFT") return <ErrorBox message="Bài đã giao thì không sửa nội dung được (có thể gia hạn)." />;
  const s = data.summary;
  return (
    <div>
      <PageHeader title={`Sửa: ${s.title}`} back={{ href: `/giao-vien/bai-tap/${id}`, label: "Chi tiết bài" }} />
      <HomeworkComposer initial={{
        id, classId: s.classId, title: s.title, instructions: data.instructions ?? "", subjectCode: s.subjectCode ?? "TOAN", dueAt: s.dueAt,
        maxAttempts: s.maxAttempts, showAnswers: s.showAnswers, items: data.items.map((i) => ({ question: i.question, points: Number(i.points) })),
      }} />
    </div>
  );
}
