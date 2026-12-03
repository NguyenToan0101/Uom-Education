"use client";

import { useParams } from "next/navigation";
import QRCode from "qrcode";
import { useState } from "react";
import { adultApi, errorMessage } from "@/lib/api";
import { ANIMALS } from "@/lib/constants";
import { ErrorBox, PageHeader } from "@/components/adult/AdultShell";

interface LoginCard { studentId: string; givenName: string; fullName: string; className: string; classCode: string; pictureAnimals: string[]; qrToken: string }

export default function LoginCards() {
  const { id } = useParams<{ id: string }>();
  const [cards, setCards] = useState<(LoginCard & { qr: string })[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function issue() {
    if (!confirm("Phát hành thẻ mới cho cả lớp? Thẻ QR cũ sẽ hết hiệu lực.")) return;
    setBusy(true);
    setError(null);
    try {
      const list = await adultApi.post<LoginCard[]>(`/api/classes/${id}/login-cards`, {});
      const origin = window.location.origin;
      setCards(await Promise.all(list.map(async (c) => ({
        ...c, qr: await QRCode.toDataURL(`${origin}/hoc-sinh/qr#t=${encodeURIComponent(c.qrToken)}`, { margin: 1, width: 220, errorCorrectionLevel: "M" }),
      }))));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }


  return (
    <div>
      <PageHeader title="Thẻ đăng nhập" back={{ href: `/giao-vien/lop/${id}`, label: "Về lớp" }}
        subtitle="Mỗi thẻ có mã QR (quét để vào thẳng) và mật khẩu hình dự phòng. Thẻ chứa thông tin đăng nhập – phát tận tay, không chụp ảnh đăng lên mạng."
        actions={<>
          <button className="btn-secondary" onClick={issue} disabled={busy}>{cards ? "Phát hành lại" : "Tạo thẻ"}</button>
          {cards && <button className="btn-primary" onClick={() => window.print()}>🖨️ In</button>}
        </>} />
      {error && <ErrorBox message={error} />}
      {!cards && !error && <p className="text-sm text-slate-500">Bấm “Tạo thẻ” để phát hành thẻ cho cả lớp. Mã QR chỉ hiển thị một lần – hãy in ngay.</p>}
      {cards && (
        <div className="grid grid-cols-2 gap-4 print:gap-2 md:grid-cols-3">
          {cards.map((c) => (
            <div key={c.studentId} className="break-inside-avoid rounded-2xl border-2 border-dashed border-brand-300 bg-white p-4 text-center font-kid">
              <p className="text-sm font-bold text-brand-700">🌱 Ươm · Lớp {c.className}</p>
              <p className="text-2xl font-extrabold">{c.givenName}</p>
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img src={c.qr} alt={`Mã QR đăng nhập của ${c.givenName}`} className="mx-auto my-2 h-40 w-40" />
              <p className="text-sm">Mã lớp: <b className="font-mono">{c.classCode}</b></p>
              <p className="text-2xl">{c.pictureAnimals.map((a) => ANIMALS[a]?.emoji ?? a).join(" → ")}</p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
