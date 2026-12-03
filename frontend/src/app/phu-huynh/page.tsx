"use client";

import Link from "next/link";
import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { Empty, ErrorBox, Loading, PageHeader } from "@/components/adult/AdultShell";
import ConsentCard, { type Child } from "@/components/adult/ConsentCard";

export default function ParentHome() {
  const { data, error, loading, reload } = useLoad(() => adultApi.get<Child[]>("/api/parent/children"));
  const [msg, setMsg] = useState<string | null>(null);
  if (loading) return <Loading />;
  if (error) return <ErrorBox message={error} onRetry={reload} />;
  return (
    <div className="space-y-6">
      <PageHeader title="Con của tôi" subtitle="Theo dõi việc học, đặt thời gian dùng mỗi ngày và quản lý quyền xử lý dữ liệu của con." />
      {msg && <p className="rounded-lg bg-brand-50 p-3 text-sm text-brand-800">{msg}</p>}
      {(data ?? []).length === 0 ? <Empty>Chưa có học sinh nào được liên kết với tài khoản này. Liên hệ giáo viên chủ nhiệm để được liên kết.</Empty> : (
        <div className="grid gap-4 md:grid-cols-2">
          {(data ?? []).map((c) => (
            <div key={c.studentId} className="card p-5">
              <div className="flex items-center gap-3">
                <div className="grid h-12 w-12 place-items-center rounded-full bg-brand-100 text-2xl">🧒</div>
                <div className="flex-1"><p className="text-lg font-bold">{c.givenName}</p><p className="text-sm text-slate-500">Lớp {c.className}</p></div>
                <Link href={`/phu-huynh/hoc-sinh/${c.studentId}`} className="btn-primary">Xem tiến bộ →</Link>
              </div>
              <ConsentCard child={c} onChanged={(m) => { setMsg(m); reload(); }} onError={(e) => setMsg(errorMessage(e))} />
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
