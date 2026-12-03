"use client";

import { clearSession, loadSession, type Kind } from "./session";

export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string, public fields?: Record<string, string>) {
    super(message);
  }
}

type Body = unknown;

async function request<T>(kind: Kind, method: string, path: string, body?: Body, init?: RequestInit): Promise<T> {
  const session = loadSession(kind);
  const headers: Record<string, string> = {};
  if (session) headers["Authorization"] = `Bearer ${session.accessToken}`;
  let payload: BodyInit | undefined;
  if (body instanceof FormData) payload = body;
  else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  let res: Response;
  try {
    res = await fetch(path, { method, headers, body: payload, ...init });
  } catch {
    throw new ApiError(0, "NETWORK", "Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại nhé.");
  }
  if (res.status === 401 && session) {
    clearSession(kind);
    if (typeof window !== "undefined") {
      window.location.href = kind === "student" ? "/hoc-sinh/dang-nhap" : "/dang-nhap";
    }
  }
  if (!res.ok) {
    let code = "HTTP_" + res.status;
    let message = "Có lỗi xảy ra, vui lòng thử lại.";
    let fields: Record<string, string> | undefined;
    try {
      const p = await res.json();
      code = p.code ?? code;
      message = p.detail ?? p.message ?? message;
      fields = p.fields;
    } catch {
      /* không phải JSON */
    }
    throw new ApiError(res.status, code, message, fields);
  }
  if (res.status === 204) return undefined as T;
  const type = res.headers.get("content-type") ?? "";
  if (type.includes("json")) return (await res.json()) as T;
  return (await res.blob()) as unknown as T;
}

function client(kind: Kind) {
  return {
    get: <T>(path: string) => request<T>(kind, "GET", path),
    post: <T>(path: string, body?: Body) => request<T>(kind, "POST", path, body),
    put: <T>(path: string, body?: Body) => request<T>(kind, "PUT", path, body),
    del: <T>(path: string) => request<T>(kind, "DELETE", path),
    blob: (path: string) => request<Blob>(kind, "GET", path),
  };
}

/** Gọi API với phiên học sinh. */
export const studentApi = client("student");
/** Gọi API với phiên người lớn (giáo viên, phụ huynh, quản trị). */
export const adultApi = client("adult");
/** Gọi API không cần đăng nhập. */
export const publicApi = {
  get: <T>(path: string) => request<T>("student", "GET", path, undefined, { headers: {} }),
  post: <T>(path: string, body?: Body) => request<T>("student", "POST", path, body),
};

export function errorMessage(e: unknown): string {
  if (e instanceof ApiError) return e.message;
  if (e instanceof Error) return e.message;
  return "Có lỗi xảy ra";
}
