# Kiến trúc nền tảng Ươm

> "Ươm" là tên tạm (mã `uom`) – đổi được ở một chỗ: `backend/pom.xml` (groupId/artifactId), package `vn.uom`, và biến `APP_NAME` trong `.env`.

## 0. Các giá trị còn để trống trong yêu cầu – mặc định đang dùng

| Tham số | Mặc định | Đổi ở đâu |
|---|---|---|
| Tên dự án | Ươm | xem ghi chú trên |
| Nhà cung cấp LLM | **Chỉ model miễn phí**: chuỗi dự phòng Gemini → Groq (→ OpenRouter `:free` / Ollama tự host), giao thức tương thích OpenAI | `ai-service/.env`: `LLM_PROVIDER=gemini,groq`, `*_API_KEY`, `*_MODEL` |
| Số ngày giữ audio luyện đọc | **7 ngày** (tác vụ `AudioRetentionJob` chạy mỗi giờ) | `uom.reading.audio-retention-days` |
| Số học sinh thi đồng thời (mục tiêu thiết kế) | 2.000 / một cụm triển khai | kiểm chứng bằng k6 (xem §9) |
| Đội / thời gian | chưa có → lộ trình tính theo sprint 2 tuần | §11 |

---

## 1. Tổng quan

```mermaid
flowchart LR
  subgraph Client["Next.js (web, ưu tiên máy tính bảng)"]
    S[Học sinh] --- T[Giáo viên / Tổ trưởng] --- P[Phụ huynh] --- A[Quản trị]
  end
  Client -->|REST + JWT| BE
  subgraph BE["Backend – Spring Boot 3 modular monolith"]
    direction TB
    CORE["LÕI: identity · content · questionbank · learning · rewards · notification"]
    MOD["PHÂN HỆ: homework · adaptivemath · exam · reading · coding · handwriting · dashboard"]
    MOD -->|chỉ qua API công khai của lõi| CORE
  end
  BE --> PG[(PostgreSQL)]
  BE --> RD[(Redis)]
  BE --> S3[(MinIO)]
  BE -->|REST, dữ liệu đã ẩn danh| AI["AI service – FastAPI"]
  AI --> LLM[[LLM provider]]
  AI --> RD
```

Nguyên tắc:

1. **Một khối triển khai, nhiều module có ranh giới cứng.** Dùng Spring Modulith: mỗi module là một package cấp 1 dưới `vn.uom`. Kiểu nằm ở gốc package là API công khai; mọi thứ trong `*.internal` là riêng tư. Test `ModularityTests` làm build thất bại nếu module A chạm vào phần nội bộ của module B hoặc có vòng phụ thuộc.
2. **Phân hệ phụ thuộc vào lõi, lõi không biết phân hệ.** Phân hệ giao tiếp với nhau qua sự kiện (Spring application events, được Modulith lưu bền trong bảng `event_publication` nên không mất khi ứng dụng sập giữa chừng).
3. **Một nguồn sự thật cho kết quả học tập:** `LearningEventService.record(...)`. Không phân hệ nào có bảng "điểm" riêng để báo cáo; các bảng riêng của phân hệ (ví dụ `exam_attempt`) chỉ lưu trạng thái nghiệp vụ, còn kết quả theo câu/kỹ năng luôn đi vào `learning_event`.
4. **AI là dịch vụ tư vấn, con người quyết định.** Không câu hỏi, đề hay điểm nào do AI tạo ra được phát hành/chốt mà không có giáo viên xác nhận.

## 2. Cấu trúc thư mục

```
/docker-compose.yml          Postgres, Redis, MinIO, Mailpit (+ backend, ai-service khi cần)
/backend                     Spring Boot (Java 21, Maven)
  src/main/java/vn/uom/
    shared/                  bảo mật, JWT, lỗi API, mã hóa trường, thời gian – module "mở"
    identity/                trường, lớp, học sinh, phụ huynh, giáo viên, đăng nhập hình ảnh/QR, AccessPolicy
    content/                 Môn → Bộ sách → Lớp → Chủ đề → Bài học; Kỹ năng (yêu cầu cần đạt)
    questionbank/            ngân hàng câu hỏi + bộ chấm tự động theo loại câu
    learning/                LearningEventService, tiến độ kỹ năng
    rewards/                 sao, chuỗi ngày học, huy hiệu (nghe sự kiện học tập)
    notification/            thông báo trong ứng dụng + email
    ai/                      AiClient – gọi ai-service (gợi ý câu hỏi, chấm tự luận, chấm đọc)
    wellbeing/               giới hạn thời gian dùng mỗi ngày (ScreenTime), nhịp heartbeat
    homework/                bài tập về nhà: soạn, giao, làm, chấm, nhắc hạn
    adaptivemath/            Toán thích ứng: DifficultySelector, phiên luyện tập
    dashboard/               báo cáo lớp / học sinh, báo cáo tuần cho phụ huynh
    reading/                 luyện đọc to: bài đọc, ghi âm (BlobStore), kết quả từng tiếng
    exam/ coding/ handwriting/   (giai đoạn sau – chưa làm)
  src/main/resources/db/migration/   Flyway
/ai-service                  FastAPI (Python 3.12)
  app/llm/                   OpenAICompatibleProvider (Gemini/Groq/OpenRouter/Ollama), ChainProvider, Fake
  app/reading/               ASR (Whisper qua Groq / tự host) + so khớp từng tiếng (Levenshtein, phân biệt sai dấu)
  app/prompts/templates/     prompt template YAML có version
  app/qa/                    kiểm tra chất lượng (sympy cho toán, …)
/frontend                    Next.js 15 + TypeScript + Tailwind
  src/app/hoc-sinh/          khu học sinh (giao diện trẻ em)
  src/app/giao-vien/ phu-huynh/ quan-tri/   khu người lớn (bảng điều khiển)
  src/components/questions/  QuestionPlayer – trình làm 8 loại câu, dùng chung
/docs                        tài liệu này, ADR
```

## 3. Lõi chung – mô hình dữ liệu

```mermaid
erDiagram
  SCHOOL ||--o{ SCHOOL_CLASS : has
  SCHOOL ||--o{ USER_ACCOUNT : employs
  SCHOOL_CLASS ||--o{ STUDENT : contains
  SCHOOL_CLASS ||--o{ CLASS_TEACHER : taught_by
  USER_ACCOUNT ||--o{ CLASS_TEACHER : teaches
  USER_ACCOUNT ||--o{ PARENT_STUDENT : parent_of
  STUDENT ||--o{ PARENT_STUDENT : child_of
  STUDENT ||--o{ PARENTAL_CONSENT : covered_by
  SUBJECT ||--o{ TEXTBOOK : has
  BOOK_SERIES ||--o{ TEXTBOOK : publishes
  TEXTBOOK ||--o{ TOPIC : contains
  TOPIC ||--o{ LESSON : contains
  SUBJECT ||--o{ SKILL : defines
  LESSON }o--o{ SKILL : lesson_skill
  QUESTION }o--o{ SKILL : question_skill
  QUESTION }o--|| LESSON : from
  STUDENT ||--o{ LEARNING_EVENT : produces
  STUDENT ||--o{ SKILL_PROGRESS : has
```

Quyết định đáng chú ý:

- **Khối** không cần bảng riêng: là cột `grade_level` (1–5) của lớp. Trường → Khối → Lớp được suy ra.
- **Kỹ năng (yêu cầu cần đạt) gắn với Môn + Lớp theo Chương trình GDPT 2018, KHÔNG gắn với bộ sách.** Bài học của cả 3 bộ sách ánh xạ về cùng một tập kỹ năng (`lesson_skill`). Nhờ vậy báo cáo theo kỹ năng so sánh được giữa các lớp dùng bộ sách khác nhau, và ngân hàng câu hỏi tái sử dụng chéo bộ sách.
- **Học sinh không có email, không có mật khẩu chữ.** Bảng `student` tách khỏi `user_account` (người lớn) vì vòng đời, cách đăng nhập và mức nhạy cảm khác nhau.
- **ID:** UUID cho thực thể lộ ra ngoài (tránh đoán ID); `bigint identity` cho `learning_event` (khối lượng lớn).

### 3.1 Đăng nhập học sinh

1. Nhập **mã lớp** (6 ký tự, bảng chữ không gây nhầm: không có O/0/I/1) → `GET /api/auth/classes/{code}/roster` trả danh sách **tên gọi + hình đại diện** (không trả họ đầy đủ, không trả ID nội bộ khác ngoài UUID).
2. Chọn tên mình → chọn **2 hình con vật theo thứ tự** trong 12 hình → `POST /api/auth/student/picture-login`.
3. Hoặc quét **thẻ QR** do giáo viên in: QR chứa token ngẫu nhiên 32 byte; server chỉ lưu SHA-256 của token; giáo viên có thể thu hồi (tạo lại) bất cứ lúc nào.

12 hình × 11 = 132 tổ hợp – yếu nếu không có rào chắn, nên bắt buộc:
- Khóa học sinh 5 phút sau 5 lần sai liên tiếp (Redis, `LoginAttemptGuard`), giáo viên mở khóa được.
- Giới hạn tần suất theo IP cho endpoint roster/login.
- Mật khẩu hình **mã hóa AES-GCM** (không băm): không gian chỉ 132 tổ hợp nên băm BCrypt không chống được dò offline, trong khi giáo viên cần xem lại để nhắc học sinh / in thẻ. Bảo vệ thực sự nằm ở khóa mã hóa (ngoài DB) và giới hạn số lần thử.
- Token học sinh có hạn 8 giờ (một buổi học), quyền hẹp (chỉ dữ liệu của chính mình).

### 3.2 Phân quyền (`AccessPolicy` trong module identity)

| Vai trò | Được xem dữ liệu học sinh nào |
|---|---|
| STUDENT | chính mình |
| TEACHER / HEAD_TEACHER | học sinh thuộc lớp mình được phân công (`class_teacher`) |
| PARENT | con đã liên kết (`parent_student`) **và** đã có đồng ý (`parental_consent`) |
| SCHOOL_ADMIN | học sinh cùng trường |

Mọi controller truy vấn dữ liệu học sinh gọi `AccessPolicy.requireCanViewStudent(...)`. Kiểm tra theo dữ liệu (không chỉ theo vai trò) nên giáo viên lớp 3A không đọc được lớp 3B dù cùng vai trò.

## 4. Kết quả học tập dùng chung

```sql
learning_event(
  id bigint identity, school_id uuid, student_id uuid,
  module varchar(32),            -- HOMEWORK | ADAPTIVE_MATH | EXAM | READING | CODING | HANDWRITING
  activity_id varchar(64),       -- id bài tập / phiên luyện / lượt thi … của phân hệ
  question_id uuid null,
  skill_ids uuid[] not null,     -- ≥ 1 kỹ năng
  is_correct boolean null,       -- null khi chưa/không chấm đúng-sai (tự luận chờ chấm)
  score numeric(6,2), max_score numeric(6,2),
  duration_ms int, attempt_no int,
  occurred_at timestamptz, created_at timestamptz,
  idempotency_key varchar(100) unique   -- chống ghi trùng khi client gửi lại
)
```

- Chỉ ghi qua `LearningEventService.record(RecordLearningEvent)`. Service kiểm tra: kỹ năng tồn tại, `0 ≤ score ≤ max_score`, học sinh tồn tại; ghi sự kiện; cập nhật `skill_progress`; phát `LearningEventRecorded` (rewards, dashboard, adaptivemath nghe sự kiện này).
- **Sửa điểm** (ví dụ giáo viên chốt lại điểm tự luận) không UPDATE bản ghi cũ mà ghi sự kiện mới có `supersedes_id` → giữ được lịch sử, báo cáo lấy bản mới nhất.
- `skill_progress(student_id, skill_id, attempts, correct, recent_window, mastery, next_review_at)` là bảng tổng hợp đọc nhanh cho dashboard và cho Toán thích ứng; có thể dựng lại hoàn toàn từ `learning_event`.
- Khi dữ liệu lớn: partition `learning_event` theo tháng (`occurred_at`) – đã chừa sẵn vì khóa chính không phụ thuộc thứ khác.

## 5. Ngân hàng câu hỏi & chấm tự động

`question(id, school_id null = kho chung, type, level M1/M2/M3 null, lesson_id, body jsonb, status DRAFT|APPROVED|ARCHIVED, source MANUAL|AI|IMPORT, usage_count, observed_correct_rate, created_by …)` + `question_skill`.

`body` là JSON đa hình theo `type`, ánh xạ sang `sealed interface QuestionBody` trong Java:

| type | body (rút gọn) | Chấm |
|---|---|---|
| SINGLE_CHOICE | `options[{id,text,mediaId}], correctOptionId` | tự động |
| MULTIPLE_CHOICE | `options, correctOptionIds[]` | tự động; mặc định đúng hết mới có điểm, cấu hình được cho điểm từng phần |
| TRUE_FALSE | `statements[{id,text,answer}]` | tự động, điểm theo từng ý |
| MATCHING | `left[], right[], pairs{leftId:rightId}` | tự động, theo từng cặp |
| ORDERING | `items[], correctOrder[]` | tự động |
| FILL_BLANK | `text có {{b1}}, blanks{b1:[đáp án chấp nhận]}` | tự động; chuẩn hóa Unicode NFC, khoảng trắng, (tùy chọn) không phân biệt hoa thường; số so sánh theo giá trị |
| SHORT_ANSWER / ESSAY | `rubric[{criterion, points, descriptors}]` | AI gợi ý → giáo viên chốt |

Câu có hình/âm thanh: mọi loại đều có `stemMedia[]`/`mediaId` trỏ tới MinIO – không phải loại riêng.

`AnswerGrader` là hàm thuần (không DB) dùng chung cho Bài tập, Toán thích ứng, Kiểm tra định kỳ.

## 6. Phần thưởng & thông báo

- Nghe `LearningEventRecorded`: cộng sao theo quy tắc (cấu hình), cập nhật chuỗi ngày học theo **giờ Việt Nam** (Asia/Ho_Chi_Minh), xét huy hiệu theo mã luật (`FIRST_STEP`, `STREAK_7`, `SKILL_MASTER`…).
- Không có API xếp hạng giữa học sinh. Dữ liệu sao chỉ trả cho chính học sinh, phụ huynh của em, giáo viên lớp.
- Thông báo: bảng `notification` (trong ứng dụng) + gửi email bất đồng bộ cho người lớn. Học sinh không nhận email.

## 7. AI service

```
POST /questions/suggest            gợi ý câu hỏi cho 1 bài học (Bài tập về nhà)
POST /exam/generate                tạo job sinh đề theo ma trận → 202 + job_id
GET  /jobs/{id}                    tiến trình job
POST /exam/question/regenerate     tạo lại 1 câu, giữ mức + chủ đề
POST /grading/essay                gợi ý điểm + nhận xét theo hướng dẫn chấm
POST /reading/assess               ASR + so khớp văn bản (giai đoạn 3)
POST /handwriting/score            (giai đoạn 4)
```

- **Lớp trừu tượng LLM:** `LLMProvider.generate_json(LLMRequest) -> LLMResult(text, usage, model)`. `OpenAICompatibleProvider` dùng cho mọi nhà cung cấp miễn phí (chỉ khác base URL, khoá, model); `ChainProvider` thử lần lượt và tạm bỏ qua 60 giây nhà cung cấp trả 429; `FakeProvider` cho test. JSON mode `json_object` + schema nhúng trong prompt (tự hạ về không ràng buộc nếu model không hỗ trợ).
- **Prompt là dữ liệu:** `app/prompts/templates/<id>/v<N>.yaml` gồm system, user (Jinja2), JSON schema đầu ra, tham số model. Mỗi kết quả ghi lại `template_id@version` để truy vết.
- **Structured output bắt buộc:** model bị ràng buộc bởi JSON schema; server vẫn validate lại bằng `jsonschema` + kiểm tra nghiệp vụ; sai → retry (tối đa 2 lần) kèm thông báo lỗi.
- **Không gửi thông tin cá nhân:** backend chỉ gửi nội dung học thuật (bài làm đã ẩn danh, không tên/mã HS). AI service còn có lớp `PIIGuard` chặn request chứa email, số điện thoại, chuỗi giống mã định danh.
- **Hạn mức:** gói miễn phí giới hạn số request, nên đếm **số lượt gọi** theo trường/tháng (`MONTHLY_REQUEST_QUOTA_PER_SCHOOL`), kiểm tra **trước** khi gọi; ghi token để theo dõi; cache theo hash(template@version + input) trong Redis.
- **Luyện đọc:** ASR không nhận văn bản mẫu làm gợi ý (tránh "nghe theo đáp án"); so khớp theo âm tiết, phân loại ĐÚNG / SAI DẤU / SAI / BỎ SÓT; độ chính xác = (đúng + 0,5 × sai dấu) / tổng.
- **Sinh đề chạy bất đồng bộ:** job trong Redis (danh sách + trạng thái), worker sinh từng ô ma trận song song có giới hạn, cập nhật tiến trình để frontend hiển thị.

## 8. Phân hệ F – Kiểm tra định kỳ (thiết kế trước cho giai đoạn 2)

### 8.1 Quy định là dữ liệu cấu hình

Bảng `assessment_policy` (seed theo Thông tư 27/2020, chỉnh được bởi quản trị):
- `term`: MID_1, END_1, MID_2, END_YEAR; `grade_levels`; `subjects` (TV, Toán, Ngoại ngữ 1, LS&ĐL, Khoa học, Tin học & Công nghệ ở cuối kỳ; lớp 4–5 thêm giữa kỳ Toán, TV).
- `levels`: M1/M2/M3 kèm mô tả; `default_ratio` 50/30/20.
- `scale_max` = 10; `rounding` = HALF_UP về số nguyên (ví dụ 6,5 → 7) – cấu hình được.

### 8.2 Vòng đời đề

```mermaid
stateDiagram-v2
  [*] --> SETUP
  SETUP --> MATRIX: chọn kỳ/lớp/môn/bộ sách/phạm vi
  MATRIX --> GENERATING: ma trận hợp lệ
  GENERATING --> TEACHER_REVIEW: job xong (câu lỗi được đánh dấu, không bị loại)
  TEACHER_REVIEW --> GENERATING: tạo lại câu
  TEACHER_REVIEW --> DEPT_REVIEW: GV xác nhận & bật duyệt tổ
  TEACHER_REVIEW --> APPROVED: GV xác nhận & tắt duyệt tổ
  DEPT_REVIEW --> TEACHER_REVIEW: tổ trưởng trả lại + góp ý
  DEPT_REVIEW --> APPROVED
  APPROVED --> PUBLISHED: tạo mã đề, xuất file / lên lịch thi
  PUBLISHED --> CLOSED --> GRADED
```

Bảng chính: `exam` (thiết lập), `exam_matrix_cell` (chủ đề × mức × loại × số câu × điểm), `exam_spec_item` (bản đặc tả: ô → kỹ năng), `exam_version` (ảnh chụp bất biến mỗi lần chuyển trạng thái → lịch sử phiên bản), `exam_item` (câu nháp: `locked`, `warnings jsonb`, `origin`), `exam_variant` (mã đề = hoán vị câu + phương án, lưu seed), `exam_window` (giờ mở/đóng), `exam_attempt`, `exam_answer`, `exam_grade`, `exam_audit_log`.

Kiểm tra ma trận (thuần, có unit test): tổng điểm = 10; mọi chủ đề trong phạm vi có ≥ 1 câu; tỉ lệ M1/M2/M3 lệch mặc định > 10% → cảnh báo; tổng thời gian dự kiến ≤ thời gian làm bài.

### 8.3 Kiểm tra chất lượng câu do AI sinh (pipeline, mỗi bước chỉ thêm cảnh báo)

1. Schema + nghiệp vụ (đúng 1 đáp án đúng với SINGLE_CHOICE, phương án không trùng…).
2. Toán: AI phải trả `verification.expression` dạng sympy; service tự tính và so với đáp án; kiểm tra phạm vi số theo lớp (ví dụ lớp 1 trong phạm vi 100; lớp 2 chỉ chia trong bảng) – bảng giới hạn là cấu hình theo lớp/chủ đề.
3. Phạm vi kiến thức: kỹ năng của câu phải thuộc tập kỹ năng của các bài đã chọn.
4. Ngôn ngữ: độ dài câu/từ theo lớp, danh sách từ cấm, kiểm chính tả (từ điển âm tiết tiếng Việt), lượt kiểm duyệt nội dung nhạy cảm.
5. Trùng lặp: chuẩn hóa văn bản → so khớp MinHash/trigram (`pg_trgm`) với ngân hàng và đề cũ của trường.

### 8.4 Thi online

- Đồng hồ do **server** quyết định (`deadline_at` của lượt thi); client chỉ hiển thị.
- Tự lưu từng câu: client gửi `{attemptId, questionId, answer, seq}`; server ghi Redis (nhanh) + đẩy xuống Postgres theo lô; `seq` tăng dần để bỏ bản cũ đến muộn. Client đồng thời giữ hàng đợi trong IndexedDB → mất mạng vẫn làm tiếp, có mạng lại thì đồng bộ.
- Nộp bài idempotent (`exam_attempt.status` chuyển SUBMITTED một lần, nộp lại trả kết quả cũ). Hết giờ → job tự nộp bài.
- Đề chỉ trả về sau `opens_at`; mọi lượt xem/sửa đề ghi `exam_audit_log`.

## 9. Yêu cầu phi chức năng

- **Dữ liệu trẻ em** (phù hợp Nghị định 13/2023/NĐ-CP về bảo vệ dữ liệu cá nhân – dữ liệu trẻ em cần đồng ý của cha mẹ): thu thập tối thiểu (học sinh chỉ cần tên gọi, họ tên, lớp; không ngày sinh bắt buộc); `parental_consent` có phiên bản điều khoản; họ tên đầy đủ và SĐT phụ huynh mã hóa AES-GCM ở tầng ứng dụng; yêu cầu xóa dữ liệu (`data_deletion_request`) → job xóa/ẩn danh hóa và ghi biên bản; audio tự xóa sau N ngày.
- **Hiệu năng:** trang chính < 2 s (SSR + cache CDN tài nguyên tĩnh); thi đồng thời: đường ghi nóng chỉ chạm Redis; kiểm chứng bằng kịch bản k6 trong `perf/`.
- **Kiểm thử:** unit test cho service thuần (chấm, ma trận, làm tròn, streak); integration test API với Testcontainers (Postgres, Redis thật); test riêng luồng thi (mất mạng, hết giờ, nộp trùng); `ModularityTests` kiểm ranh giới module.

## 10. Quy ước API

- REST JSON, tiền tố `/api`, lỗi theo RFC 9457 (`application/problem+json`) với `code` máy đọc được và `detail` tiếng Việt.
- Phân trang `?page=&size=`; thời gian ISO-8601 UTC, hiển thị theo giờ VN ở client.
- OpenAPI tự sinh tại `/swagger-ui.html` (dev).

## 11. Lộ trình (sprint 2 tuần)

| Giai đoạn | Sprint | Nội dung |
|---|---|---|
| 1 | 1 | Khung dự án, lõi identity/content/questionbank/learning/rewards/notification ✅ |
| 1 | 2 | Frontend: đăng nhập học sinh bằng hình, khung giao diện trẻ em, trình làm câu hỏi cho 8 loại câu; khu giáo viên/phụ huynh/quản trị riêng ✅ |
| 1 | 3–4 | Bài tập về nhà (soạn, giao, làm, làm lại, thông báo) + AI gợi ý câu hỏi + AI gợi ý điểm tự luận ✅ |
| 1 | 5 | Toán thích ứng (bộ chọn độ khó thay thế được, ôn giãn cách) ✅ |
| 1 | 6 | Dashboard GV/PH cơ bản, giới hạn thời gian dùng, nhập dữ liệu kho nội dung ✅ |
| 3 | (làm sớm) | Luyện đọc AI ✅ |
| 2 | 7–11 | ⏸ (chưa làm theo yêu cầu) Kiểm tra định kỳ: thiết lập & ma trận → job sinh đề + QA → duyệt (GV, tổ) → mã đề + xuất PDF/DOCX → thi online → chấm + báo cáo + ngân hàng |
| 3 | 12–15 | ⏸ Lập trình Blockly + trình soạn màn chơi |
| 4 | 16+ | ⏸ Tập viết, ESP32 (Web Serial), chấm phiếu trắc nghiệm bằng ảnh |
