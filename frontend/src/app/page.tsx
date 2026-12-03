import Link from "next/link";

export default function Landing() {
  return (
    <div className="min-h-screen bg-gradient-to-b from-brand-50 via-white to-sun-100">
      <header className="mx-auto flex max-w-5xl items-center justify-between px-6 py-5">
        <span className="font-kid text-3xl font-extrabold text-brand-700">🌱 Ươm</span>
        <Link href="/dang-nhap" className="btn-secondary font-adult">Đăng nhập người lớn</Link>
      </header>
      <main className="mx-auto max-w-5xl px-6 pb-16 pt-6">
        <h1 className="max-w-2xl font-kid text-5xl font-extrabold leading-tight text-ink">
          Ươm mầm thói quen học tập, <span className="text-brand-600">mỗi ngày một chút.</span>
        </h1>
        <p className="mt-4 max-w-2xl font-adult text-lg text-slate-600">
          Bài tập về nhà, luyện Toán thích ứng và luyện đọc to cho học sinh tiểu học – bám sát Chương trình GDPT 2018.
          Thầy cô bớt việc chấm, phụ huynh biết con đang ở đâu.
        </p>
        <div className="mt-10 grid gap-6 md:grid-cols-2">
          <Link href="/hoc-sinh/dang-nhap"
            className="group rounded-[32px] bg-brand-500 p-8 font-kid text-white shadow-pop transition hover:-translate-y-1 hover:bg-brand-600">
            <div className="text-7xl transition group-hover:animate-wiggle">🎒</div>
            <h2 className="mt-3 text-4xl font-extrabold">Con là học sinh</h2>
            <p className="mt-1 text-xl opacity-90">Vào lớp bằng mã lớp và 2 con vật bí mật</p>
          </Link>
          <Link href="/dang-nhap"
            className="group rounded-[32px] border border-slate-200 bg-white p-8 font-adult shadow-card transition hover:-translate-y-1 hover:border-brand-300">
            <div className="flex gap-2 text-5xl"><span>👩‍🏫</span><span>👨‍👩‍👧</span><span>🏫</span></div>
            <h2 className="mt-4 text-2xl font-bold">Giáo viên · Phụ huynh · Nhà trường</h2>
            <p className="mt-1 text-slate-600">Giao bài, chấm bài, theo dõi tiến bộ, đặt giới hạn thời gian dùng.</p>
          </Link>
        </div>
        <div className="mt-12 grid gap-4 font-adult text-sm text-slate-600 sm:grid-cols-3">
          <div className="card p-4"><b className="text-ink">🔒 Bảo vệ dữ liệu trẻ em</b><p>Theo Nghị định 13/2023: cần phụ huynh đồng ý trước khi xử lý giọng nói, AI không nhận tên học sinh.</p></div>
          <div className="card p-4"><b className="text-ink">⏰ Học vừa đủ</b><p>Phụ huynh đặt số phút mỗi ngày; hết giờ ứng dụng nhắc con nghỉ.</p></div>
          <div className="card p-4"><b className="text-ink">🤖 AI hỗ trợ, thầy cô quyết định</b><p>AI gợi ý câu hỏi và điểm, giáo viên duyệt trước khi tới học sinh.</p></div>
        </div>
      </main>
    </div>
  );
}
