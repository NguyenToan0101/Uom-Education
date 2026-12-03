package vn.uom.reading.internal;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import vn.uom.content.ContentCatalog;
import vn.uom.content.SkillRef;

import java.time.Clock;

/** Vài bài đọc mẫu lớp 2 (kho chung) – văn bản tự soạn cho môi trường dev. */
@Component
@Order(30)
@ConditionalOnProperty(name = "uom.dev-seed", havingValue = "true")
class DevReadingSeeder implements ApplicationRunner {
    private final ReadingPassageRepository passages;
    private final ContentCatalog content;
    private final Clock clock;

    DevReadingSeeder(ReadingPassageRepository passages, ContentCatalog content, Clock clock) {
        this.passages = passages;
        this.content = content;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (passages.count() > 0) return;
        SkillRef skill = content.skillByCode("TV.2.DOC.01").orElse(null);
        if (skill == null) return;
        save("Chú mèo con", "Nhà em có một chú mèo con. Lông mèo trắng như bông. Mỗi sáng, mèo nằm sưởi nắng bên hiên nhà. "
                + "Em rất yêu chú mèo nhỏ của em.", skill);
        save("Buổi sáng ở quê", "Trời vừa sáng, gà trống đã gáy vang. Bà em ra vườn hái rau. Ông em tưới cây cau. "
                + "Em dậy sớm quét sân cùng mẹ.", skill);
        save("Cây bàng sân trường", "Sân trường em có một cây bàng to. Mùa hè, lá bàng xanh mát. Giờ ra chơi, chúng em "
                + "ngồi dưới gốc bàng đọc truyện và kể chuyện cho nhau nghe.", skill);
    }

    private void save(String title, String body, SkillRef skill) {
        passages.save(new ReadingPassage(null, 2, title, body, skill.id(), null, clock.instant()));
    }
}
