-- Phân hệ B – Toán thích ứng. Phiên luyện tập; kết quả từng câu đi vào learning_event (module ADAPTIVE_MATH).

create table practice_session (
    id                   uuid primary key,
    student_id           uuid        not null references student (id) on delete cascade,
    school_id            uuid        not null references school (id),
    skill_id             uuid        not null references skill (id),
    target_count         int         not null default 10 check (target_count between 3 and 30),
    answered             int         not null default 0,
    correct              int         not null default 0,
    correct_streak       int         not null default 0,
    wrong_streak         int         not null default 0,
    current_question_id  uuid,
    current_level        varchar(2),
    served               jsonb       not null default '[]'::jsonb,   -- id các câu đã ra trong phiên (theo thứ tự)
    started_at           timestamptz not null default now(),
    last_activity_at     timestamptz not null default now(),
    ended_at             timestamptz,
    version              int         not null default 0
);
create index ix_practice_student on practice_session (student_id, started_at desc);
