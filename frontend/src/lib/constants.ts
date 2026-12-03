export const ANIMALS: Record<string, { emoji: string; label: string }> = {
  MEO: { emoji: "🐱", label: "Mèo" }, CHO: { emoji: "🐶", label: "Chó" }, GA: { emoji: "🐔", label: "Gà" },
  VIT: { emoji: "🦆", label: "Vịt" }, THO: { emoji: "🐰", label: "Thỏ" }, CA: { emoji: "🐟", label: "Cá" },
  VOI: { emoji: "🐘", label: "Voi" }, KHI: { emoji: "🐒", label: "Khỉ" }, HUOU: { emoji: "🦒", label: "Hươu cao cổ" },
  GAU: { emoji: "🐻", label: "Gấu" }, CHIM: { emoji: "🐦", label: "Chim" }, RUA: { emoji: "🐢", label: "Rùa" },
};

export const AVATARS: Record<string, string> = {
  sun: "☀️", moon: "🌙", star: "⭐", cloud: "☁️", flower: "🌸", tree: "🌳",
  rocket: "🚀", kite: "🪁", ball: "⚽", boat: "⛵", apple: "🍎", rainbow: "🌈",
};

export const avatar = (code: string | null | undefined) => (code && AVATARS[code]) || "🌱";

export const BADGE_ICONS: Record<string, string> = {
  sprout: "🌱", flame: "🔥", fire: "🎇", trophy: "🏆", star: "🌟", medal: "🏅",
};

export const SUBJECTS: Record<string, string> = {
  TIENG_VIET: "Tiếng Việt", TOAN: "Toán", NGOAI_NGU_1: "Tiếng Anh", DAO_DUC: "Đạo đức",
  TU_NHIEN_XA_HOI: "Tự nhiên và Xã hội", KHOA_HOC: "Khoa học", LICH_SU_DIA_LI: "Lịch sử và Địa lí",
  TIN_HOC_CONG_NGHE: "Tin học và Công nghệ",
};

export const QUESTION_TYPES: Record<string, string> = {
  SINGLE_CHOICE: "Trắc nghiệm 1 đáp án", MULTIPLE_CHOICE: "Trắc nghiệm nhiều đáp án", TRUE_FALSE: "Đúng / Sai",
  MATCHING: "Nối", ORDERING: "Sắp xếp", FILL_BLANK: "Điền vào chỗ trống", SHORT_ANSWER: "Trả lời ngắn", ESSAY: "Tự luận",
};

export const MASTERY: Record<string, { label: string; kid: string; color: string }> = {
  NOT_STARTED: { label: "Chưa học", kid: "Chưa thử", color: "bg-slate-100 text-slate-600" },
  LEARNING: { label: "Đang học", kid: "Đang tập", color: "bg-sky2-100 text-sky-800" },
  NEEDS_REVIEW: { label: "Cần ôn", kid: "Ôn lại nhé", color: "bg-sun-100 text-amber-800" },
  MASTERED: { label: "Thành thạo", kid: "Giỏi rồi!", color: "bg-brand-100 text-brand-800" },
};

export const ROLE_LABELS: Record<string, string> = {
  TEACHER: "Giáo viên", HEAD_TEACHER: "Tổ trưởng", PARENT: "Phụ huynh", SCHOOL_ADMIN: "Quản trị trường",
  SYSTEM_ADMIN: "Quản trị hệ thống", STUDENT: "Học sinh",
};

export const PRAISE = ["Giỏi quá!", "Tuyệt vời!", "Chính xác!", "Con làm đúng rồi!", "Siêu quá!", "Hay lắm!"];
export const ENCOURAGE = ["Chưa đúng rồi, không sao cả!", "Cố lên, lần sau con sẽ làm được!", "Mình xem lại cùng nhau nhé!"];
export const pick = <T,>(xs: T[]) => xs[Math.floor(Math.random() * xs.length)];
