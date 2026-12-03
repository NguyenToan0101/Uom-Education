"use client";

import { useState } from "react";
import { adultApi } from "@/lib/api";
import { Modal } from "./AdultShell";

export interface Child { studentId: string; givenName: string; className: string; consentGiven: boolean; requiredTermsVersion: string }

/** Đồng ý xử lý dữ liệu cá nhân của trẻ (Nghị định 13/2023/NĐ-CP, Điều 20). */
export default function ConsentCard({ child, onChanged, onError }: { child: Child; onChanged: (msg: string) => void; onError: (e: unknown) => void }) {
  const [open, setOpen] = useState(false);
  const [agree, setAgree] = useState(false);
  const [del, setDel] = useState(false);
  const [reason, setReason] = useState("");

  return (
    <div className={`mt-4 rounded-lg p-3 text-sm ${child.consentGiven ? "bg-brand-50" : "bg-amber-50"}`}>
      {child.consentGiven ? (
        <p>✅ Đã đồng ý điều khoản xử lý dữ liệu (phiên bản {child.requiredTermsVersion}). Con dùng được Luyện đọc bằng giọng nói và AI gợi ý chấm bài.</p>
      ) : (
        <p>⚠️ Chưa đồng ý điều khoản xử lý dữ liệu. Con vẫn làm bài tập và luyện Toán bình thường, nhưng <b>chưa dùng được Luyện đọc (ghi âm)</b> và giáo viên không dùng AI chấm bài của con.</p>
      )}
      <div className="mt-2 flex flex-wrap gap-3">
        {child.consentGiven
          ? <button className="text-slate-600 underline" onClick={async () => { if (!confirm("Rút lại đồng ý? Các tính năng giọng nói và AI sẽ tắt với con.")) return; try { await adultApi.del(`/api/parent/children/${child.studentId}/consent`); onChanged("Đã rút lại đồng ý."); } catch (e) { onError(e); } }}>Rút lại đồng ý</button>
          : <button className="btn-primary" onClick={() => setOpen(true)}>Xem & đồng ý</button>}
        <button className="text-slate-600 underline" onClick={() => setDel(true)}>Yêu cầu xoá dữ liệu</button>
      </div>

      {open && (
        <Modal title="Điều khoản xử lý dữ liệu cá nhân của trẻ" onClose={() => setOpen(false)}>
          <div className="max-h-72 space-y-2 overflow-y-auto text-sm text-slate-700">
            <p>Ươm xử lý dữ liệu học tập của <b>{child.givenName}</b> để giao bài, chấm bài và báo cáo tiến bộ cho thầy cô và gia đình.</p>
            <p>Khi gia đình đồng ý, Ươm được phép thêm:</p>
            <ul className="list-inside list-disc">
              <li><b>Ghi âm giọng đọc</b> khi con luyện đọc, chuyển cho dịch vụ nhận dạng giọng nói để chấm. Ghi âm <b>tự động xoá sau 7 ngày</b>.</li>
              <li><b>Gửi câu trả lời tự luận</b> (không kèm tên, mã học sinh) tới dịch vụ AI để gợi ý điểm cho giáo viên. Giáo viên luôn là người quyết định điểm.</li>
            </ul>
            <p>Dữ liệu không dùng cho quảng cáo, không bán cho bên thứ ba. Gia đình có thể rút lại đồng ý hoặc yêu cầu xoá dữ liệu bất cứ lúc nào.</p>
            <p className="text-xs text-slate-500">Phiên bản điều khoản: {child.requiredTermsVersion}</p>
          </div>
          <label className="mt-3 flex items-start gap-2 text-sm"><input type="checkbox" className="mt-1" checked={agree} onChange={(e) => setAgree(e.target.checked)} /> Tôi là cha/mẹ hoặc người giám hộ hợp pháp của {child.givenName} và đồng ý với các nội dung trên.</label>
          <div className="mt-4 flex justify-end gap-2">
            <button className="btn-secondary" onClick={() => setOpen(false)}>Để sau</button>
            <button className="btn-primary" disabled={!agree} onClick={async () => {
              try { await adultApi.post(`/api/parent/children/${child.studentId}/consent`, { termsVersion: child.requiredTermsVersion }); setOpen(false); onChanged("Cảm ơn! Đã ghi nhận đồng ý."); } catch (e) { onError(e); }
            }}>Đồng ý</button>
          </div>
        </Modal>
      )}
      {del && (
        <Modal title="Yêu cầu xoá dữ liệu" onClose={() => setDel(false)}>
          <p className="text-sm text-slate-600">Nhà trường sẽ xem xét và xoá dữ liệu cá nhân của {child.givenName} theo quy định. Kết quả học tập đã ghi vào sổ điểm của trường có thể phải lưu theo quy định ngành giáo dục.</p>
          <textarea className="input mt-3 min-h-20" placeholder="Lý do (tuỳ chọn)" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={1000} />
          <div className="mt-4 flex justify-end gap-2">
            <button className="btn-secondary" onClick={() => setDel(false)}>Huỷ</button>
            <button className="btn-danger" onClick={async () => { try { await adultApi.post(`/api/parent/children/${child.studentId}/deletion-request`, { reason }); setDel(false); onChanged("Đã gửi yêu cầu xoá dữ liệu tới nhà trường."); } catch (e) { onError(e); } }}>Gửi yêu cầu</button>
          </div>
        </Modal>
      )}
    </div>
  );
}
