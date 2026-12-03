-- Dữ liệu tham chiếu dùng ở mọi môi trường.

insert into subject (code, name, sort_order) values
    ('TIENG_VIET',        'Tiếng Việt',              1),
    ('TOAN',              'Toán',                    2),
    ('NGOAI_NGU_1',       'Ngoại ngữ 1 (Tiếng Anh)', 3),
    ('DAO_DUC',           'Đạo đức',                 4),
    ('TU_NHIEN_XA_HOI',   'Tự nhiên và Xã hội',      5),
    ('KHOA_HOC',          'Khoa học',                6),
    ('LICH_SU_DIA_LI',    'Lịch sử và Địa lí',       7),
    ('TIN_HOC_CONG_NGHE', 'Tin học và Công nghệ',    8);

insert into book_series (code, name) values
    ('KNTT', 'Kết nối tri thức với cuộc sống'),
    ('CTST', 'Chân trời sáng tạo'),
    ('CD',   'Cánh diều');

insert into badge (code, name, description, icon) values
    ('FIRST_STEP',  'Bước đầu tiên',   'Hoàn thành câu trả lời đúng đầu tiên',  'sprout'),
    ('STREAK_3',    'Chăm chỉ 3 ngày', 'Học 3 ngày liên tiếp',                  'flame'),
    ('STREAK_7',    'Chăm chỉ 1 tuần', 'Học 7 ngày liên tiếp',                  'fire'),
    ('STREAK_30',   'Bền bỉ 30 ngày',  'Học 30 ngày liên tiếp',                 'trophy'),
    ('STARS_100',   'Trăm sao',        'Sưu tầm được 100 ngôi sao',             'star'),
    ('SKILL_MASTER','Thành thạo',      'Thành thạo kỹ năng đầu tiên',           'medal');
