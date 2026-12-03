-- Phân hệ A – Bài tập về nhà. Bảng chỉ lưu trạng thái nghiệp vụ; kết quả theo câu/kỹ năng đi vào learning_event.

create table homework (
    id                uuid primary key,
    school_id         uuid         not null references school (id),
    class_id          uuid         not null references school_class (id) on delete cascade,
    created_by        uuid         not null references user_account (id),
    title             varchar(200) not null,
    instructions      text,
    subject_code      varchar(32)  references subject (code),
    status            varchar(16)  not null default 'DRAFT',        -- DRAFT | ASSIGNED | CLOSED
    due_at            timestamptz,
    max_attempts      int          not null default 3 check (max_attempts between 1 and 10),
    show_answers      varchar(16)  not null default 'AFTER_SUBMIT', -- AFTER_SUBMIT | AFTER_DUE | NEVER
    assigned_at       timestamptz,
    reminder_sent_at  timestamptz,
    created_at        timestamptz  not null default now(),
    updated_at        timestamptz  not null default now(),
    version           int          not null default 0
);
create index ix_homework_class on homework (class_id, status);
create index ix_homework_due on homework (status, due_at);

create table homework_item (
    homework_id  uuid         not null references homework (id) on delete cascade,
    position     int          not null,
    question_id  uuid         not null references question (id),
    points       numeric(5,2) not null default 1 check (points > 0),
    primary key (homework_id, position)
);

-- answers: {questionId: Answer}; results: {questionId: ItemResult} (xem HomeworkGrading)
create table homework_attempt (
    id             uuid primary key,
    homework_id    uuid         not null references homework (id) on delete cascade,
    student_id     uuid         not null references student (id) on delete cascade,
    attempt_no     int          not null,
    status         varchar(16)  not null default 'IN_PROGRESS',     -- IN_PROGRESS | SUBMITTED
    answers        jsonb        not null default '{}'::jsonb,
    results        jsonb,
    score          numeric(6,2),
    max_score      numeric(6,2),
    needs_grading  boolean      not null default false,
    late           boolean      not null default false,
    duration_ms    int,
    started_at     timestamptz  not null default now(),
    submitted_at   timestamptz,
    version        int          not null default 0,
    unique (homework_id, student_id, attempt_no)
);
create unique index ux_attempt_in_progress on homework_attempt (homework_id, student_id) where status = 'IN_PROGRESS';
create index ix_attempt_student on homework_attempt (student_id, homework_id);
