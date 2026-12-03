package vn.uom.shared.time;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    /** Mọi thời điểm lưu UTC; dùng Clock để test điều khiển được thời gian. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Múi giờ nghiệp vụ (ngày học, chuỗi ngày, lịch thi): Asia/Ho_Chi_Minh. */
    @Bean
    ZoneId businessZone(@Value("${uom.time-zone:Asia/Ho_Chi_Minh}") String zone) {
        return ZoneId.of(zone);
    }
}
