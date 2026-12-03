"use client";

/**
 * Phiên đăng nhập lưu trong localStorage, TÁCH RIÊNG học sinh và người lớn: máy tính bảng dùng chung trên lớp có thể
 * vừa mở trang học sinh vừa mở trang giáo viên mà không đè phiên của nhau.
 */
export type Kind = "student" | "adult";

export interface StudentProfile {
  id: string;
  givenName: string;
  avatar: string;
  gradeLevel: number;
  className: string;
}

export interface AdultProfile {
  id: string;
  displayName: string;
  roles: string[];
}

export interface Session<P> {
  accessToken: string;
  expiresAt: string;
  profile: P;
}

const KEY: Record<Kind, string> = { student: "uom.student", adult: "uom.adult" };

export function loadSession<P>(kind: Kind): Session<P> | null {
  if (typeof window === "undefined") return null;
  try {
    const raw = window.localStorage.getItem(KEY[kind]);
    if (!raw) return null;
    const s = JSON.parse(raw) as Session<P>;
    if (new Date(s.expiresAt).getTime() <= Date.now()) {
      window.localStorage.removeItem(KEY[kind]);
      return null;
    }
    return s;
  } catch {
    return null;
  }
}

export function saveSession<P>(kind: Kind, s: Session<P>) {
  window.localStorage.setItem(KEY[kind], JSON.stringify(s));
}

export function clearSession(kind: Kind) {
  window.localStorage.removeItem(KEY[kind]);
}

export function homeForRoles(roles: string[]): string {
  if (roles.includes("TEACHER") || roles.includes("HEAD_TEACHER")) return "/giao-vien";
  if (roles.includes("PARENT")) return "/phu-huynh";
  if (roles.includes("SCHOOL_ADMIN") || roles.includes("SYSTEM_ADMIN")) return "/quan-tri";
  return "/";
}
