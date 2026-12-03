"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { errorMessage, publicApi } from "@/lib/api";
import { saveSession, type StudentProfile } from "@/lib/session";

/**
 * Thẻ QR in cho học sinh chứa đường dẫn /hoc-sinh/qr#t=<token>. Token nằm sau dấu # nên không bị gửi lên máy chủ web
 * hay lưu trong nhật ký truy cập – chỉ trang này đọc và gửi qua API đăng nhập.
 */
export default function QrLogin() {
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const token = new URLSearchParams(window.location.hash.slice(1)).get("t");
    history.replaceState(null, "", window.location.pathname);
    if (!token) {
      setError("Thẻ không hợp lệ.");
      return;
    }
    publicApi.post<{ accessToken: string; expiresAt: string; student: StudentProfile }>("/api/auth/student/qr-login", { token })
      .then((res) => {
        saveSession("student", { accessToken: res.accessToken, expiresAt: res.expiresAt, profile: res.student });
        router.replace("/hoc-sinh");
      })
      .catch((e) => setError(errorMessage(e)));
  }, [router]);

  return (
    <div className="grid min-h-screen place-items-center bg-brand-50 p-6 text-center font-kid">
      {error ? (
        <div className="kid-card max-w-md">
          <div className="text-6xl">🙈</div>
          <p className="mt-2 text-2xl font-bold">{error}</p>
          <a href="/hoc-sinh/dang-nhap" className="kid-btn-primary mt-4">Đăng nhập bằng hình</a>
        </div>
      ) : (
        <div className="text-3xl font-bold"><span className="inline-block animate-floaty text-6xl">🌱</span><br />Đang vào lớp…</div>
      )}
    </div>
  );
}
