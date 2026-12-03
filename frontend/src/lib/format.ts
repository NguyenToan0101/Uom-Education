const TZ = "Asia/Ho_Chi_Minh";

export function fmtDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  return new Intl.DateTimeFormat("vi-VN", { timeZone: TZ, hour: "2-digit", minute: "2-digit", day: "2-digit", month: "2-digit" })
    .format(new Date(iso));
}

export function fmtDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  return new Intl.DateTimeFormat("vi-VN", { timeZone: TZ, day: "2-digit", month: "2-digit", year: "numeric" }).format(new Date(iso));
}

export function fmtRelative(iso: string | null | undefined): string {
  if (!iso) return "chưa có";
  const diff = Date.now() - new Date(iso).getTime();
  const m = Math.round(diff / 60000);
  if (m < 1) return "vừa xong";
  if (m < 60) return `${m} phút trước`;
  const h = Math.round(m / 60);
  if (h < 24) return `${h} giờ trước`;
  const d = Math.round(h / 24);
  return `${d} ngày trước`;
}

export function dueLabel(iso: string | null | undefined): string {
  if (!iso) return "Không hạn";
  const ms = new Date(iso).getTime() - Date.now();
  if (ms < 0) return "Đã hết hạn";
  const h = ms / 3600000;
  if (h < 24) return `Còn ${Math.max(1, Math.round(h))} giờ`;
  return `Còn ${Math.round(h / 24)} ngày`;
}

export const pct = (x: number | null | undefined) => (x == null ? "—" : `${Math.round(x * 100)}%`);

export function score(s: number | null | undefined, max: number | null | undefined): string {
  if (s == null || max == null) return "—";
  const f = (n: number) => (Math.round(n * 100) / 100).toString().replace(".", ",");
  return `${f(s)}/${f(max)}`;
}

/** Giá trị cho <input type="datetime-local"> theo giờ máy (giáo viên ở VN). */
export function toLocalInput(iso: string | null): string {
  if (!iso) return "";
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
