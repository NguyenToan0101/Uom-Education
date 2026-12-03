-- Module rewards: sao, chuỗi ngày học, huy hiệu. KHÔNG có bảng xếp hạng giữa học sinh.

create table star_ledger (
    id               bigint generated always as identity primary key,
    student_id       uuid        not null references student (id) on delete cascade,
    amount           int         not null,
    reason           varchar(40) not null,
    source_event_id  bigint,
    created_at       timestamptz not null default now(),
    unique (source_event_id, reason)      -- nhận lại cùng một sự kiện không cộng sao hai lần
);
create index ix_star_student on star_ledger (student_id);

create table student_reward_summary (
    student_id        uuid primary key references student (id) on delete cascade,
    total_stars       int  not null default 0,
    current_streak    int  not null default 0,
    longest_streak    int  not null default 0,
    last_active_date  date,
    version           int  not null default 0
);

create table badge (
    code         varchar(32)  primary key,
    name         varchar(100) not null,
    description  text         not null,
    icon         varchar(64)  not null
);

create table student_badge (
    student_id  uuid        not null references student (id) on delete cascade,
    badge_code  varchar(32) not null references badge (code),
    awarded_at  timestamptz not null default now(),
    primary key (student_id, badge_code)
);

-- Module notification
create table notification (
    id              uuid primary key,
    recipient_kind  varchar(8)   not null,   -- USER | STUDENT
    recipient_id    uuid         not null,
    type            varchar(40)  not null,
    title           varchar(200) not null,
    body            text         not null,
    link            varchar(300),
    read_at         timestamptz,
    created_at      timestamptz  not null default now()
);
create index ix_notification_recipient on notification (recipient_kind, recipient_id, created_at desc);

-- Spring Modulith: nhật ký sự kiện giữa các module (đảm bảo listener chạy lại nếu ứng dụng sập)
create table event_publication (
    id                uuid primary key,
    listener_id       text                     not null,
    event_type        text                     not null,
    serialized_event  text                     not null,
    publication_date  timestamp with time zone not null,
    completion_date   timestamp with time zone
);
create index ix_event_publication_completion on event_publication (completion_date);
