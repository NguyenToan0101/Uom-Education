"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { adultApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import type { ClassSummary } from "@/lib/types";
import { Empty, Loading, PageHeader } from "@/components/adult/AdultShell";
import HomeworkTable from "@/components/adult/HomeworkTable";

export default function HomeworkIndex() {
  const classes = useLoad(() => adultApi.get<ClassSummary[]>("/api/classes/mine"));
  const [classId, setClassId] = useState<string | null>(null);
  useEffect(() => { if (!classId && classes.data?.length) setClassId(classes.data[0].id); }, [classes.data, classId]);
  if (classes.loading) return <Loading />;
  return (
    <div>
      <PageHeader title="Bài tập về nhà" subtitle="Giao bài, theo dõi nộp bài và chấm câu tự luận"
        actions={<Link href={`/giao-vien/bai-tap/moi${classId ? `?classId=${classId}` : ""}`} className="btn-primary">+ Giao bài mới</Link>} />
      {(classes.data ?? []).length === 0 ? <Empty>Bạn chưa có lớp.</Empty> : (
        <>
          <div className="mb-4 flex flex-wrap gap-2">
            {(classes.data ?? []).map((c) => (
              <button key={c.id} onClick={() => setClassId(c.id)}
                className={`rounded-full px-4 py-1.5 text-sm font-medium ${c.id === classId ? "bg-brand-600 text-white" : "bg-white text-slate-600 ring-1 ring-slate-200"}`}>Lớp {c.name}</button>
            ))}
          </div>
          {classId && <HomeworkTable classId={classId} />}
        </>
      )}
    </div>
  );
}
