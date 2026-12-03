"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { errorMessage } from "./api";

/** Tải dữ liệu bất đồng bộ với trạng thái loading/error và hàm tải lại. */
export function useLoad<T>(fn: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const fnRef = useRef(fn);
  fnRef.current = fn;

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await fnRef.current());
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void reload();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  return { data, error, loading, reload, setData };
}

/** Đọc đề bằng giọng tiếng Việt của trình duyệt (cho bé lớp 1–2 chưa đọc thạo). */
export function speak(text: string) {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
  const clean = text.replace(/\{\{\w+\}\}/g, " chỗ trống ");
  const u = new SpeechSynthesisUtterance(clean);
  u.lang = "vi-VN";
  u.rate = 0.9;
  const vi = window.speechSynthesis.getVoices().find((v) => v.lang.toLowerCase().startsWith("vi"));
  if (vi) u.voice = vi;
  window.speechSynthesis.cancel();
  window.speechSynthesis.speak(u);
}
