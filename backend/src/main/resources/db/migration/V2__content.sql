-- Module content: Môn → Bộ sách → Lớp (sách giáo khoa) → Chủ đề → Bài học; Kỹ năng (yêu cầu cần đạt).

create table subject (
    code        varchar(32)  primary key,      -- TOAN, TIENG_VIET, ...
    name        varchar(100) not null,
    sort_order  int          not null default 0
);

create table book_series (
    code  varchar(16)  primary key,            -- KNTT, CTST, CD
    name  varchar(100) not null
);

create table textbook (
    id                uuid primary key,
    subject_code      varchar(32)  not null references subject (code),
    book_series_code  varchar(16)  not null references book_series (code),
    grade_level       int          not null check (grade_level between 1 and 5),
    volume            int          not null default 1,     -- tập 1 / tập 2
    title             varchar(200) not null,
    unique (subject_code, book_series_code, grade_level, volume)
);

create table topic (
    id           uuid primary key,
    textbook_id  uuid         not null references textbook (id) on delete cascade,
    title        varchar(300) not null,
    sort_order   int          not null default 0
);

create table lesson (
    id          uuid primary key,
    topic_id    uuid         not null references topic (id) on delete cascade,
    title       varchar(300) not null,
    sort_order  int          not null default 0,
    week_no     int                              -- tuần học dự kiến, giúp chọn "phạm vi đến tuần X"
);

-- Yêu cầu cần đạt theo Chương trình GDPT 2018: gắn với môn + lớp, KHÔNG gắn với bộ sách.
create table skill (
    id            uuid primary key,
    code          varchar(40)  not null unique,  -- ví dụ TOAN.2.PT.03
    subject_code  varchar(32)  not null references subject (code),
    grade_level   int          not null check (grade_level between 1 and 5),
    strand        varchar(120),                  -- mạch kiến thức: "Số và phép tính", ...
    description   text         not null
);
create index ix_skill_subject_grade on skill (subject_code, grade_level);

create table lesson_skill (
    lesson_id  uuid not null references lesson (id) on delete cascade,
    skill_id   uuid not null references skill (id) on delete cascade,
    primary key (lesson_id, skill_id)
);
create index ix_lesson_skill_skill on lesson_skill (skill_id);
