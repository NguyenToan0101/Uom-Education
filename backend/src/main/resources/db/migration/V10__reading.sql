-- Phân hệ C – Luyện đọc AI. Âm thanh lưu trên MinIO và TỰ XÓA sau uom.reading.audio-retention-days (mặc định 7 ngày);
-- kết quả chấm (từng tiếng) được giữ lại. Kết quả học tập đi vào learning_event (module READING).

create table reading_passage (
    id           uuid primary key,
    school_id    uuid         references school (id),          -- null = kho chung
    grade_level  int          not null check (grade_level between 1 and 5),
    title        varchar(200) not null,
    body         text         not null,
    skill_id     uuid         not null references skill (id),
    status       varchar(16)  not null default 'ACTIVE',       -- ACTIVE | ARCHIVED
    created_by   uuid,
    created_at   timestamptz  not null default now()
);
create index ix_passage_grade on reading_passage (grade_level, status);

create table reading_attempt (
    id                  uuid primary key,
    passage_id          uuid          not null references reading_passage (id),
    student_id          uuid          not null references student (id) on delete cascade,
    school_id           uuid          not null references school (id),
    audio_key           varchar(200),
    audio_content_type  varchar(80),
    audio_deleted_at    timestamptz,
    duration_ms         int,
    status              varchar(16)   not null default 'PENDING',   -- PENDING | ASSESSED | FAILED
    result              jsonb,
    accuracy            numeric(4,3),
    words_per_minute    numeric(6,1),
    stars               int,
    created_at          timestamptz   not null default now(),
    assessed_at         timestamptz
);
create index ix_reading_student on reading_attempt (student_id, created_at desc);
create index ix_reading_audio_retention on reading_attempt (created_at) where audio_deleted_at is null and audio_key is not null;
