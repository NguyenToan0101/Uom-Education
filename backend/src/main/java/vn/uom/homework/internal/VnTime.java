package vn.uom.homework.internal;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

final class VnTime {
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private VnTime() {}

    static String format(Instant t) {
        return FMT.format(t.atZone(ZONE));
    }
}
