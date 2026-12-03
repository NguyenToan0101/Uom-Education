"use client";

import { useSearchParams } from "next/navigation";
import { Suspense } from "react";
import HomeworkComposer from "@/components/adult/HomeworkComposer";
import { Loading, PageHeader } from "@/components/adult/AdultShell";

function NewHomework() {
  const params = useSearchParams();
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 2);
  tomorrow.setHours(20, 0, 0, 0);
  return (
    <div>
      <PageHeader title="Giao bài mới" back={{ href: "/giao-vien/bai-tap", label: "Bài tập" }} />
      <HomeworkComposer initial={{
        classId: params.get("classId") ?? "", title: "", instructions: "", subjectCode: "TOAN", dueAt: tomorrow.toISOString(),
        maxAttempts: 2, showAnswers: "AFTER_SUBMIT", items: [],
      }} />
    </div>
  );
}

export default function Page() {
  return <Suspense fallback={<Loading />}><NewHomework /></Suspense>;
}
