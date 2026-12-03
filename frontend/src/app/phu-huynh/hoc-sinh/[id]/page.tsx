"use client";

import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { avatar } from "@/lib/constants";
import StudentReport from "@/components/adult/StudentReport";
import { PageHeader } from "@/components/adult/AdultShell";

interface ScreenTimeView { dailyMinutes: number | null; today: { usedMinutes: number; limitMinutes: number | null; remainingMinutes: number | null; locked: boolean }; lastDays: { date: string; minutes: number }[] }

export default function ChildPage() {
  const { id } = useParams<{ id: string }>();
  return (
    <div className="space-y-6">
      <StudentReport studentId={id} header={(d) => (
        <PageHeader title={`${avatar(d.avatar)} ${d.givenName}`} subtitle={`Lớp ${d.className}`} back={{ href: "/phu-huynh", label: "Con của tôi" }} />
      )} />
      <ScreenTimeCard studentId={id} />
    </div>
  );
}

function ScreenTimeCard({ studentId }: { studentId: string }) {
  const { data, reload } = useLoad(() => adultApi.get<ScreenTimeView>(`/api/parent/children/${studentId}/screen-time`), [studentId]);
  const [enabled, setEnabled] = useState(false);
  const [minutes, setMinutes] = useState(30);
  const [msg, setMsg] = useState<string | null>(null);
  useEffect(() => { if (data) { setEnabled(data.dailyMinutes != null); setMinutes(data.dailyMinutes ?? 30); } }, [data]);
  if (!data) return null;
  const max = Math.max(30, ...data.lastDays.map((d) => d.minutes), data.dailyMinutes ?? 0);

  return (
    <section className="card p-5">
      <h2 className="text-lg font-semibold">⏰ Thời gian dùng mỗi ngày</h2>
      <p className="text-sm text-slate-500">Hôm nay con đã học <b>{data.today.usedMinutes} phút</b>{data.today.limitMinutes != null && <> / {data.today.limitMinutes} phút</>}. Khi hết giờ, ứng dụng sẽ nhắc con nghỉ và khoá đến hôm sau.</p>
      <div className="mt-4 flex h-24 items-end gap-1">
        {data.lastDays.map((d) => (
          <div key={d.date} className="flex flex-1 flex-col items-center justify-end" style={{ height: "100%" }} title={`${d.date}: ${d.minutes} phút`}>
            <div className={`w-full rounded-t ${data.dailyMinutes != null && d.minutes >= data.dailyMinutes ? "bg-amber-400" : "bg-sky-400"}`} style={{ height: `${(d.minutes / max) * 100}%` }} />
            <span className="mt-1 text-[10px] text-slate-400">{d.date.slice(8, 10)}</span>
          </div>
        ))}
      </div>
      <div className="mt-4 flex flex-wrap items-center gap-4">
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={enabled} onChange={(e) => setEnabled(e.target.checked)} /> Giới hạn</label>
        <input type="range" min={10} max={120} step={5} disabled={!enabled} value={minutes} onChange={(e) => setMinutes(Number(e.target.value))} className="w-48" />
        <span className="w-20 text-sm font-semibold">{enabled ? `${minutes} phút` : "Không giới hạn"}</span>
        <button className="btn-primary" onClick={async () => {
          try { await adultApi.put(`/api/parent/children/${studentId}/screen-time`, { dailyMinutes: enabled ? minutes : null }); setMsg("Đã lưu."); reload(); }
          catch (e) { setMsg(errorMessage(e)); }
        }}>Lưu</button>
        {msg && <span className="text-sm text-slate-500">{msg}</span>}
      </div>
      <p className="mt-2 text-xs text-slate-500">Gợi ý của chuyên gia: trẻ tiểu học nên dùng thiết bị học tập 20–45 phút mỗi ngày, xen kẽ nghỉ mắt.</p>
    </section>
  );
}
