"use client";

import { useParams, useRouter } from "next/navigation";
import StudentReport from "@/components/adult/StudentReport";

export default function TeacherStudentPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  return (
    <div>
      <button onClick={() => router.back()} className="mb-2 text-sm text-slate-500 hover:text-brand-700">← Quay lại</button>
      <StudentReport studentId={id} />
    </div>
  );
}
