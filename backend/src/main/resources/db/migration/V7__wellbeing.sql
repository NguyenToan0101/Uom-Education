-- Module wellbeing: giới hạn thời gian dùng mỗi ngày do phụ huynh đặt + thời gian dùng thực tế.

create table screen_time_limit (
    student_id     uuid primary key references student (id) on delete cascade,
    daily_minutes  int         not null check (daily_minutes between 5 and 600),
    set_by         uuid        references user_account (id) on delete set null,
    updated_at     timestamptz not null default now()
);

-- Thời gian dùng theo ngày (giờ Việt Nam). Cộng dồn từ nhịp "heartbeat" của ứng dụng học sinh, server tự tính
-- khoảng cách giữa hai nhịp (giới hạn trên) nên client không tự khai thời gian được.
create table daily_usage (
    student_id         uuid        not null references student (id) on delete cascade,
    usage_date         date        not null,
    seconds            int         not null default 0,
    last_heartbeat_at  timestamptz,
    primary key (student_id, usage_date)
);
