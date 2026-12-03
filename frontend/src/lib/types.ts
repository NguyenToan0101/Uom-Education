// Kiểu dữ liệu khớp DTO của backend (vn.uom.*).

export type QuestionType =
  | "SINGLE_CHOICE" | "MULTIPLE_CHOICE" | "TRUE_FALSE" | "MATCHING" | "ORDERING" | "FILL_BLANK" | "SHORT_ANSWER" | "ESSAY";
export type Level = "M1" | "M2" | "M3";
export type Mastery = "NOT_STARTED" | "LEARNING" | "NEEDS_REVIEW" | "MASTERED";

export interface Choice { id: string; text: string; mediaId?: string | null }
export interface Statement { id: string; text: string; answer?: boolean | null }
export interface RubricItem { criterion: string; points: number; guidance?: string | null }

export type QuestionBody =
  | { type: "SINGLE_CHOICE"; stem: string; mediaIds?: string[]; options: Choice[]; correctOptionId?: string | null }
  | { type: "MULTIPLE_CHOICE"; stem: string; mediaIds?: string[]; options: Choice[]; correctOptionIds?: string[] | null }
  | { type: "TRUE_FALSE"; stem: string; mediaIds?: string[]; statements: Statement[] }
  | { type: "MATCHING"; stem: string; mediaIds?: string[]; left: Choice[]; right: Choice[]; pairs?: Record<string, string> | null }
  | { type: "ORDERING"; stem: string; mediaIds?: string[]; items: Choice[]; correctOrder?: string[] | null }
  | { type: "FILL_BLANK"; stem: string; mediaIds?: string[]; blanks: Record<string, string[]>; caseSensitive?: boolean | null }
  | { type: "SHORT_ANSWER"; stem: string; mediaIds?: string[]; sampleAnswer?: string | null; rubric?: RubricItem[] | null }
  | { type: "ESSAY"; stem: string; mediaIds?: string[]; sampleAnswer?: string | null; rubric?: RubricItem[] | null };

export type Answer =
  | { type: "SINGLE_CHOICE"; optionId: string | null }
  | { type: "MULTIPLE_CHOICE"; optionIds: string[] }
  | { type: "TRUE_FALSE"; values: Record<string, boolean> }
  | { type: "MATCHING"; pairs: Record<string, string> }
  | { type: "ORDERING"; order: string[] }
  | { type: "FILL_BLANK"; values: Record<string, string> }
  | { type: "SHORT_ANSWER" | "ESSAY"; text: string };

export interface QuestionView {
  id: string; type: QuestionType; level: Level | null; lessonId: string | null; skillIds: string[];
  body: QuestionBody; explanation: string | null; status: string; schoolId: string | null; source: string;
  observedAttempts: number; observedCorrect: number;
}

export interface SkillRef { id: string; code: string; subjectCode: string; gradeLevel: number; strand: string | null; description: string }

export interface SkillProgressView {
  skillId: string; skillCode: string; skillDescription: string; attempts: number; correct: number;
  recentAccuracy: number; mastery: Mastery; reviewDue: boolean; lastPracticedAt: string | null; nextReviewAt: string | null;
}

export interface Rewards {
  totalStars: number; currentStreak: number; longestStreak: number;
  badges: { code: string; name: string; description: string; icon: string; awardedAt: string }[];
}

export interface NotificationView { id: string; type: string; title: string; body: string; link: string | null; read: boolean; createdAt: string }

export interface UsageToday { usedMinutes: number; limitMinutes: number | null; remainingMinutes: number | null; locked: boolean }

export interface ClassSummary { id: string; name: string; gradeLevel: number; schoolYear: string; classCode: string; studentCount: number }

export interface StudentHomework {
  homeworkId: string; title: string; subjectCode: string | null; dueAt: string | null;
  state: "TODO" | "IN_PROGRESS" | "DONE" | "OVERDUE" | "CLOSED";
  attemptsUsed: number; maxAttempts: number; bestScore: number | null; maxScore: number | null; needsGrading: boolean; questionCount: number;
}
