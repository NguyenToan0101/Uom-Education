-- Module learning: bảng kết quả học tập chuẩn dùng chung cho MỌI phân hệ.
-- Chỉ được ghi qua LearningEventService.

create table learning_event (
    id               bigint generated always as identity primary key,
    school_id        uuid          not null references school (id),
    student_id       uuid          not null references student (id) on delete cascade,
    module           varchar(32)   not null,
    activity_id      varchar(64)   not null,
    question_id      uuid,
    skill_ids        uuid[]        not null check (cardinality(skill_ids) >= 1),
    is_correct       boolean,                  -- null: chưa/không chấm đúng-sai (vd tự luận chờ GV chốt)
    score            numeric(6, 2),
    max_score        numeric(6, 2),
    duration_ms      int           check (duration_ms is null or duration_ms >= 0),
    attempt_no       int           not null default 1 check (attempt_no >= 1),
    supersedes_id    bigint references learning_event (id),   -- sửa điểm = ghi bản ghi mới thay thế
    idempotency_key  varchar(100)  unique,
    occurred_at      timestamptz   not null,
    created_at       timestamptz   not null default now(),
    check (score is null or (max_score is not null and max_score > 0 and score >= 0 and score <= max_score))
);
create index ix_le_student_time on learning_event (student_id, occurred_at desc);
create index ix_le_activity on learning_event (module, activity_id);
create index ix_le_skills on learning_event using gin (skill_ids);

-- Bảng tổng hợp đọc nhanh, dựng lại được hoàn toàn từ learning_event.
create table skill_progress (
    student_id            uuid        not null references student (id) on delete cascade,
    skill_id              uuid        not null references skill (id),
    attempts              int         not null default 0,
    correct               int         not null default 0,
    recent_results        varchar(20) not null default '',   -- tối đa 20 kết quả gần nhất, '1' đúng / '0' sai, mới nhất ở cuối
    mastery               varchar(16) not null default 'NOT_STARTED',
    review_interval_days  int         not null default 0,
    last_practiced_at     timestamptz,
    next_review_at        timestamptz,
    version               int         not null default 0,
    primary key (student_id, skill_id)
);
create index ix_sp_review on skill_progress (student_id, next_review_at);
