-- Module questionbank: ngân hàng câu hỏi dùng chung cho mọi phân hệ.

create table question (
    id                 uuid primary key,
    school_id          uuid references school (id),     -- null = kho chung toàn hệ thống
    type               varchar(24)  not null,
    level              varchar(2),                       -- M1 | M2 | M3 (theo TT27), có thể null với câu luyện tập
    lesson_id          uuid references lesson (id),
    body               jsonb        not null,            -- nội dung + đáp án theo từng loại câu (QuestionBody)
    explanation        text,                             -- lời giải / hướng dẫn
    status             varchar(16)  not null default 'DRAFT',
    source             varchar(16)  not null default 'MANUAL',
    usage_count        int          not null default 0,
    observed_attempts  int          not null default 0,  -- thống kê thực tế để ước lượng độ khó
    observed_correct   int          not null default 0,
    created_by         uuid,
    created_at         timestamptz  not null default now(),
    updated_at         timestamptz  not null default now(),
    version            int          not null default 0
);
create index ix_question_lesson on question (lesson_id);
create index ix_question_school_status on question (school_id, status);

create table question_skill (
    question_id  uuid not null references question (id) on delete cascade,
    skill_id     uuid not null references skill (id),
    primary key (question_id, skill_id)
);
create index ix_question_skill_skill on question_skill (skill_id);
