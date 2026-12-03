# Ươm – nền tảng học tập cho học sinh tiểu học (lớp 1–5)

Bám sát Chương trình GDPT 2018 và 3 bộ sách (Kết nối tri thức, Chân trời sáng tạo, Cánh diều).
Một **lõi chung** + các **phân hệ** cắm vào lõi; mọi kết quả học tập đi qua một cổng duy nhất
(`LearningEventService`) để giáo viên và phụ huynh xem báo cáo thống nhất.

Thiết kế chi tiết: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```
frontend/    Next.js 15 + Tailwind – giao diện học sinh (vui, chữ to, chạm) và người lớn (bảng điều khiển)
backend/     Spring Boot 3.5 + Spring Modulith – API, dữ liệu, quyền truy cập
ai-service/  FastAPI – gọi LLM MIỄN PHÍ (Gemini / Groq / OpenRouter / Ollama) và nhận dạng giọng nói
```

## Trạng thái

| Sprint | Nội dung | Trạng thái |
|---|---|---|
| 1 | Lõi: tài khoản & lớp, đăng nhập bằng hình / QR, phân quyền theo dữ liệu, đồng ý của phụ huynh, kho nội dung, ngân hàng câu hỏi 8 loại, `learning_event`, tiến độ kỹ năng, phần thưởng, thông báo; AI service | ✅ |
| 2 | Frontend: **khu học sinh** và **khu giáo viên / phụ huynh / quản trị** tách biệt; trình làm bài 8 loại câu tối ưu máy tính bảng, đọc đề bằng giọng nói | ✅ |
| 3 | Bài tập về nhà (A): soạn bài từ ngân hàng / AI gợi ý, giao, gia hạn, đóng; làm bài tự lưu; chấm tự động + giáo viên chấm tự luận với **AI gợi ý điểm**; nhắc hạn nộp 17:00 | ✅ |
| 4 | Toán thích ứng (B): chọn kỹ năng nên học, mức M1→M3 tự điều chỉnh theo kết quả, ôn giãn cách | ✅ |
| 5 | Bảng điều khiển: lớp (cờ cảnh báo, bản đồ nhiệt học sinh × kỹ năng), học sinh, phụ huynh; báo cáo tuần qua email (CN 19:00) | ✅ |
| 6 | Giới hạn thời gian dùng mỗi ngày (phụ huynh đặt), nhập sách / kỹ năng / câu hỏi bằng JSON | ✅ |
| + | Luyện đọc to (C): ghi âm → nhận dạng giọng nói → đánh dấu từng tiếng đúng / sai dấu / sai / bỏ sót, sao, tốc độ đọc. **Ghi âm tự xoá sau 7 ngày** | ✅ |
| — | Thi trực tuyến / kiểm tra định kì (F), lập trình Blockly / ESP32 qua cổng serial (E) | ⏸ chưa làm (theo yêu cầu) |

## LLM miễn phí

`ai-service` chỉ dùng các nhà cung cấp có gói miễn phí, nối thành chuỗi dự phòng: nhà cung cấp nào hết hạn mức (HTTP 429)
sẽ tạm bỏ qua 60 giây và chuyển sang nhà cung cấp kế tiếp.

| `LLM_PROVIDER` | Lấy khoá | Model mặc định |
|---|---|---|
| `gemini` | https://aistudio.google.com/apikey | `gemini-flash-latest` |
| `groq` | https://console.groq.com/keys | `llama-3.3-70b-versatile` |
| `openrouter` | https://openrouter.ai/keys | `meta-llama/llama-3.3-70b-instruct:free` |
| `ollama` | tự cài trên máy chủ trường – dữ liệu không ra ngoài | `qwen2.5:7b` |
| `custom` | máy chủ tương thích OpenAI (vLLM, LM Studio…) | – |
| `fake` | không gọi mạng (test) | – |

Ví dụ `ai-service/.env`: `LLM_PROVIDER=gemini,groq`, `GEMINI_API_KEY=…`, `GROQ_API_KEY=…`.
Danh sách model miễn phí thay đổi thường xuyên – đổi bằng `GEMINI_MODEL`, `GROQ_MODEL`… không cần sửa mã.
Hạn mức chia công bằng giữa các trường: `MONTHLY_REQUEST_QUOTA_PER_SCHOOL` (mặc định 3000 lượt / tháng).

Nhận dạng giọng nói cho Luyện đọc: `ASR_PROVIDER=groq` (Whisper miễn phí, dùng `GROQ_API_KEY`) hoặc `custom`
(faster-whisper / speaches tự host – khuyến nghị cho dữ liệu giọng nói trẻ em).

**Bảo vệ dữ liệu trẻ em:** AI không nhận tên hay mã học sinh; ghi âm và AI chấm bài chỉ dùng khi phụ huynh đã đồng ý
(Nghị định 13/2023/NĐ-CP); ghi âm tự xoá sau 7 ngày (`uom.reading.audio-retention-days`).

## Chạy môi trường dev

Yêu cầu: Java 21, Maven 3.9+, Node 22+, Python 3.12+. Docker tuỳ chọn.

### Cách 1 – không cần Docker (nhanh nhất để xem thử)

```bash
# Backend – PostgreSQL nhúng, lưu tệp trên đĩa, dữ liệu mẫu; mất dữ liệu khi tắt
cd backend && mvn spring-boot:test-run -Dspring-boot.run.mainClass=vn.uom.LocalDevApplication

# Frontend – http://localhost:3000
cd frontend && npm install && npm run dev

# AI service (tuỳ chọn – cần cho AI gợi ý câu hỏi / chấm tự luận / luyện đọc)
cd ai-service
python -m venv .venv && .venv/Scripts/activate      # Linux/macOS: source .venv/bin/activate
pip install -e ".[dev]"
cp .env.example .env                                # điền khoá Gemini / Groq miễn phí
uvicorn app.main:create_app --factory --port 8000
```

Nếu cổng 8000 đã bị chiếm (vd. Epic Games Launcher), chạy ai-service ở cổng khác và đặt
`AI_SERVICE_URL=http://localhost:<cổng>` cho backend.

### Cách 2 – có Docker

```bash
cp .env.example .env
docker compose up -d                                # Postgres, Redis, MinIO (:9001), Mailpit (:8025)
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm run dev
```

Chạy tất cả trong container: `docker compose --profile app up -d --build` (cần `JWT_SECRET`, `FIELD_ENCRYPTION_KEY` trong `.env`).

### Dữ liệu mẫu (hồ sơ `dev`)

| Ai | Đăng nhập |
|---|---|
| Học sinh lớp 2A – http://localhost:3000/hoc-sinh/dang-nhap | mã lớp **UM2A26** → chọn tên → **An**: Mèo → Chó · **Bình**: Voi → Cá · **Chi**: Thỏ → Gấu · **Dũng**: Khỉ → Rùa · **Giang**: Gà → Vịt · **Hải**: Chim → Hươu |
| Giáo viên (kiêm tổ trưởng) – http://localhost:3000/dang-nhap | `co.lan@demo.uom.vn` / `matkhau123` |
| Phụ huynh của An | `phuhuynh@demo.uom.vn` / `matkhau123` |
| Quản trị trường | `admin@demo.uom.vn` / `matkhau123` |
| Quản trị hệ thống (nhập sách, kỹ năng) | `sysadmin@demo.uom.vn` / `matkhau123` |

Dữ liệu mẫu có: cây nội dung Toán 2 và Tiếng Việt 2, ~90 câu hỏi Toán, 3 bài đọc, ~2 tuần lịch sử luyện tập của lớp 2A
(để bảng điều khiển có số liệu; bạn Hải cố ý không học để thấy cờ cảnh báo).

## Giao diện

| Khu | Đường dẫn | Đặc điểm |
|---|---|---|
| Học sinh | `/hoc-sinh/*` | Font Baloo 2, nút ≥ 56px, biểu tượng con vật, đọc đề 🔊, khen ngợi / động viên, sao & huy hiệu, thanh điều hướng dưới (máy tính bảng), màn hình "Hết giờ" khi vượt giới hạn |
| Giáo viên | `/giao-vien/*` | Thanh bên, bảng số liệu: tổng quan lớp, bản đồ nhiệt kỹ năng, soạn & chấm bài, ngân hàng câu hỏi (soạn 8 loại, AI gợi ý, nhập JSON), in thẻ QR, nghe lại bài đọc |
| Phụ huynh | `/phu-huynh/*` | Tiến bộ của con, đặt phút dùng mỗi ngày, đồng ý / rút đồng ý xử lý dữ liệu, yêu cầu xoá dữ liệu |
| Quản trị | `/quan-tri/*` | Tạo lớp, phân công giáo viên, xem / nhập cây nội dung |

Phiên đăng nhập học sinh và người lớn lưu tách riêng, nên một máy tính bảng của lớp có thể mở cả hai khu.

## Kiểm thử

```bash
cd backend && mvn test            # unit + ModularityTests
cd backend && mvn verify          # + integration (Testcontainers, cần Docker)
cd ai-service && pytest           # dùng FakeProvider / FakeASR, không gọi mạng
cd frontend && npm run typecheck && npm run build
```

`ModularityTests` làm build thất bại nếu một module dùng phần `internal` của module khác hoặc tạo vòng phụ thuộc.

## Thêm một phân hệ mới (quy ước)

1. Tạo package `vn.uom.<phanhe>`; API công khai ở gốc package, phần còn lại trong `internal`.
2. Chỉ dùng API của lõi: `StudentDirectory`, `AccessPolicy`, `ContentCatalog`, `QuestionBank`, `AnswerGrader`,
   `LearningEventService`, `Notifier`, `ScreenTime`, `AiClient`, `BlobStore`.
3. Mọi kết quả học tập: `LearningEventService.record(...)` với `idempotencyKey` = `"{MODULE}:{attemptId}:{questionId}"`.
   Phần thưởng, thống kê câu hỏi, tiến độ kỹ năng tự cập nhật qua sự kiện `LearningEventRecorded`.
4. Bảng riêng của phân hệ: migration Flyway mới `V<n>__<phanhe>.sql`.
5. Trang học sinh: `frontend/src/app/hoc-sinh/(app)/<phanhe>`; trang giáo viên: `frontend/src/app/giao-vien/<phanhe>`.

## Triển khai (tóm tắt)

- Biến bắt buộc: `JWT_SECRET`, `FIELD_ENCRYPTION_KEY` (lưu trong secret manager – mất khoá là mất dữ liệu đã mã hoá),
  `SERVICE_TOKEN` (dùng chung backend ↔ ai-service).
- Frontend gọi API cùng origin qua rewrite `/api/*` → backend; `BACKEND_URL` được ghi vào lúc **build**.
- Đặt sau reverse proxy HTTPS (bắt buộc để trình duyệt cho dùng micro); bật `server.forward-headers-strategy=native`.
- Các tác vụ định kỳ (nhắc bài, báo cáo tuần, xoá ghi âm) chạy trong backend: nếu chạy nhiều bản backend, thêm ShedLock
  để mỗi tác vụ chỉ chạy một lần.
- Postgres: sao lưu hằng ngày + PITR. MinIO: bucket riêng tư, chỉ backend truy cập.
- Tắt Swagger ở production: `springdoc.api-docs.enabled=false`.
