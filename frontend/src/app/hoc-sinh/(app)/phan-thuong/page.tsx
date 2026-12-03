"use client";

import { studentApi } from "@/lib/api";
import { useLoad } from "@/lib/hooks";
import { BADGE_ICONS, MASTERY } from "@/lib/constants";
import { fmtDate } from "@/lib/format";
import type { SkillProgressView } from "@/lib/types";
import { KidLoading, Stars, useStudent } from "@/components/kid/KidShell";

const ALL_BADGES = [
  { code: "FIRST_STEP", name: "Bước đầu tiên", icon: "sprout" },
  { code: "STREAK_3", name: "Chăm chỉ 3 ngày", icon: "flame" },
  { code: "STREAK_7", name: "Chăm chỉ 1 tuần", icon: "fire" },
  { code: "STREAK_30", name: "Bền bỉ 30 ngày", icon: "trophy" },
  { code: "STARS_100", name: "Trăm sao", icon: "star" },
  { code: "SKILL_MASTER", name: "Thành thạo", icon: "medal" },
];

export default function Rewards() {
  const { me, rewards } = useStudent();
  const skills = useLoad(() => studentApi.get<SkillProgressView[]>(`/api/students/${me.id}/skill-progress`), [me.id]);
  if (!rewards) return <KidLoading />;
  const have = new Map(rewards.badges.map((b) => [b.code, b]));
  const extra = rewards.badges.filter((b) => !ALL_BADGES.some((x) => x.code === b.code));

  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-extrabold">🏆 Phần thưởng của {me.givenName}</h1>
      <div className="grid grid-cols-3 gap-4">
        <div className="kid-card bg-sun-100 text-center"><div className="text-5xl">⭐</div><b className="text-4xl">{rewards.totalStars}</b><p className="text-lg">ngôi sao</p></div>
        <div className="kid-card bg-berry-100 text-center"><div className="text-5xl">🔥</div><b className="text-4xl">{rewards.currentStreak}</b><p className="text-lg">ngày liền</p></div>
        <div className="kid-card bg-sky2-100 text-center"><div className="text-5xl">🚀</div><b className="text-4xl">{rewards.longestStreak}</b><p className="text-lg">kỷ lục</p></div>
      </div>

      <section>
        <h2 className="mb-3 text-2xl font-extrabold">Huy hiệu</h2>
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-6">
          {[...ALL_BADGES.map((b) => ({ ...b, got: have.get(b.code) })), ...extra.map((b) => ({ code: b.code, name: b.name, icon: b.icon, got: b }))].map((b) => (
            <div key={b.code} className={`kid-card text-center ${b.got ? "" : "opacity-40 grayscale"}`}>
              <div className="text-5xl">{BADGE_ICONS[b.icon] ?? "🏅"}</div>
              <p className="mt-1 text-lg font-bold leading-tight">{b.name}</p>
              <p className="text-sm text-slate-500">{b.got ? fmtDate(b.got.awardedAt) : "Chưa có"}</p>
            </div>
          ))}
        </div>
      </section>

      <section>
        <h2 className="mb-3 text-2xl font-extrabold">Vườn kỹ năng 🌳</h2>
        {skills.loading ? <KidLoading /> : (
          <div className="grid gap-3 sm:grid-cols-2">
            {(skills.data ?? []).map((s) => (
              <div key={s.skillId} className="kid-card flex items-center gap-3">
                <span className="text-4xl">{s.mastery === "MASTERED" ? "🌳" : s.mastery === "NEEDS_REVIEW" ? "🌿" : s.mastery === "LEARNING" ? "🌱" : "🟤"}</span>
                <span className="flex-1">
                  <span className="block text-lg font-bold leading-tight">{s.skillDescription}</span>
                  <span className={`chip text-sm ${MASTERY[s.mastery].color}`}>{MASTERY[s.mastery].kid}</span>
                </span>
                <Stars n={s.mastery === "MASTERED" ? 3 : s.mastery === "NEEDS_REVIEW" ? 2 : s.mastery === "LEARNING" ? 1 : 0} size="text-xl" />
              </div>
            ))}
            {(skills.data ?? []).length === 0 && <p className="text-xl text-slate-500">Luyện tập để trồng cây kỹ năng đầu tiên nhé!</p>}
          </div>
        )}
      </section>
    </div>
  );
}
