package vn.uom;

import org.springframework.boot.SpringApplication;
import vn.uom.support.EmbeddedPostgresConfig;

/**
 * Chạy thử toàn bộ backend KHÔNG cần Docker: PostgreSQL nhúng, lưu tệp trên đĩa, khóa đăng nhập trong bộ nhớ.
 * <pre>mvn spring-boot:test-run</pre>
 * Dữ liệu mất khi tắt. Dùng docker compose + hồ sơ dev cho môi trường giống thật.
 */
public class LocalDevApplication {
    public static void main(String[] args) {
        System.setProperty("spring.profiles.active", "dev");
        System.setProperty("uom.security.login-guard", "memory");
        System.setProperty("uom.storage.type", "filesystem");
        System.setProperty("management.health.redis.enabled", "false");
        SpringApplication.from(UomApplication::main).with(EmbeddedPostgresConfig.class).run(args);
    }
}
