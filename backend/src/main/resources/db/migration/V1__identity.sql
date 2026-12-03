-- Module identity: trường, lớp, học sinh, người lớn (giáo viên/phụ huynh/quản trị), liên kết và đồng ý.

create table school (
    id          uuid primary key,
    code        varchar(32)  not null unique,
    name        varchar(200) not null,
    province    varchar(100),
    -- cấu hình riêng của trường, ví dụ {"departmentReviewRequired": true}
    settings    jsonb        not null default '{}'::jsonb,
    created_at  timestamptz  not null default now()
);

-- Tài khoản người lớn. Học sinh KHÔNG nằm ở đây (không email, không mật khẩu chữ).
create table user_account (
    id             uuid primary key,
    school_id      uuid references school (id),
    email          varchar(254) not null unique,
    password_hash  varchar(100) not null,
    display_name   varchar(120) not null,
    phone_enc      text,                       -- AES-GCM (FieldCipher)
    status         varchar(16)  not null default 'ACTIVE',
    created_at     timestamptz  not null default now()
);

create table user_role (
    user_id  uuid        not null references user_account (id) on delete cascade,
    role     varchar(32) not null,
    primary key (user_id, role)
);

create table school_class (
    id           uuid primary key,
    school_id    uuid        not null references school (id),
    name         varchar(20) not null,               -- "2A"
    grade_level  int         not null check (grade_level between 1 and 5),
    school_year  varchar(9)  not null,               -- "2026-2027"
    class_code   varchar(6)  not null unique,        -- mã lớp để học sinh đăng nhập
    created_at   timestamptz not null default now(),
    unique (school_id, school_year, name)
);

-- Phân công giáo viên. subject_code null = giáo viên chủ nhiệm (dạy nhiều môn).
create table class_teacher (
    class_id      uuid        not null references school_class (id) on delete cascade,
    teacher_id    uuid        not null references user_account (id) on delete cascade,
    homeroom      boolean     not null default false,
    primary key (class_id, teacher_id)
);

create table student (
    id                    uuid primary key,
    school_id             uuid        not null references school (id),
    class_id              uuid        not null references school_class (id),
    given_name            varchar(60) not null,      -- tên gọi hiển thị khi chọn tên đăng nhập
    full_name_enc         text        not null,      -- họ tên đầy đủ, AES-GCM
    avatar                varchar(32) not null,
    picture_password_enc  text        not null,      -- 2 con vật theo thứ tự, AES-GCM (xem ARCHITECTURE §3.1)
    qr_token_hash         varchar(64) unique,           -- SHA-256 hex của token trên thẻ QR
    status                varchar(16) not null default 'ACTIVE',
    created_at            timestamptz not null default now(),
    deleted_at            timestamptz
);
create index ix_student_class on student (class_id) where deleted_at is null;

create table parent_student (
    parent_id     uuid        not null references user_account (id) on delete cascade,
    student_id    uuid        not null references student (id) on delete cascade,
    relationship  varchar(20) not null default 'PARENT',
    primary key (parent_id, student_id)
);

-- Đồng ý của phụ huynh cho việc xử lý dữ liệu của con (bắt buộc trước khi phụ huynh xem dữ liệu
-- và trước khi dùng các tính năng AI xử lý bài làm của học sinh).
create table parental_consent (
    id             uuid primary key,
    student_id     uuid        not null references student (id) on delete cascade,
    parent_id      uuid        not null references user_account (id) on delete cascade,
    terms_version  varchar(20) not null,
    granted_at     timestamptz not null default now(),
    revoked_at     timestamptz
);
create index ix_consent_student on parental_consent (student_id) where revoked_at is null;

create table data_deletion_request (
    id            uuid primary key,
    student_id    uuid        not null,             -- không FK: bản ghi tồn tại sau khi học sinh bị xóa
    requested_by  uuid        not null references user_account (id),
    reason        text,
    status        varchar(16) not null default 'PENDING',
    requested_at  timestamptz not null default now(),
    completed_at  timestamptz
);
