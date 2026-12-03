package vn.uom.identity.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.shared.security.Role;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

/**
 * Dữ liệu mẫu cho môi trường dev (uom.dev-seed=true). Chạy một lần: bỏ qua nếu trường DEMO đã tồn tại.
 * Tài khoản: co.lan@demo.uom.vn, admin@demo.uom.vn, phuhuynh@demo.uom.vn, sysadmin@demo.uom.vn – mật khẩu "matkhau123".
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "uom.dev-seed", havingValue = "true")
class DevIdentitySeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevIdentitySeeder.class);
    static final String DEMO_CLASS_CODE = "UM2A26";
    static final String DEV_PASSWORD = "matkhau123";

    private final SchoolRepository schools;
    private final UserAccountRepository users;
    private final SchoolClassRepository classes;
    private final ClassTeacherRepository classTeachers;
    private final StudentRepository students;
    private final ParentStudentRepository parentLinks;
    private final ParentalConsentRepository consents;
    private final PasswordEncoder encoder;
    private final Clock clock;

    DevIdentitySeeder(SchoolRepository schools, UserAccountRepository users, SchoolClassRepository classes,
                      ClassTeacherRepository classTeachers, StudentRepository students,
                      ParentStudentRepository parentLinks, ParentalConsentRepository consents,
                      PasswordEncoder encoder, Clock clock) {
        this.schools = schools;
        this.users = users;
        this.classes = classes;
        this.classTeachers = classTeachers;
        this.students = students;
        this.parentLinks = parentLinks;
        this.consents = consents;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (schools.findByCode("DEMO").isPresent()) return;

        School school = schools.save(new School("DEMO", "Trường Tiểu học Ươm (demo)", "Hà Nội"));
        String hash = encoder.encode(DEV_PASSWORD);
        UserAccount teacher = users.save(new UserAccount(school.getId(), "co.lan@demo.uom.vn", hash,
                "Cô Lan", EnumSet.of(Role.TEACHER, Role.HEAD_TEACHER)));
        users.save(new UserAccount(school.getId(), "admin@demo.uom.vn", hash, "Quản trị trường",
                EnumSet.of(Role.SCHOOL_ADMIN)));
        users.save(new UserAccount(null, "sysadmin@demo.uom.vn", hash, "Quản trị hệ thống",
                EnumSet.of(Role.SYSTEM_ADMIN)));
        UserAccount parent = users.save(new UserAccount(school.getId(), "phuhuynh@demo.uom.vn", hash,
                "Phụ huynh bé An", EnumSet.of(Role.PARENT)));

        SchoolClass c2a = classes.save(new SchoolClass(school.getId(), "2A", 2, "2026-2027", DEMO_CLASS_CODE));
        classTeachers.save(new ClassTeacher(c2a.getId(), teacher.getId(), true));

        record Kid(String given, String full, String avatar, PicturePassword.Animal a, PicturePassword.Animal b) {}
        List<Kid> kids = List.of(
                new Kid("An", "Nguyễn Minh An", "sun", PicturePassword.Animal.MEO, PicturePassword.Animal.CHO),
                new Kid("Bình", "Trần Gia Bình", "rocket", PicturePassword.Animal.VOI, PicturePassword.Animal.CA),
                new Kid("Chi", "Lê Bảo Chi", "flower", PicturePassword.Animal.THO, PicturePassword.Animal.GAU),
                new Kid("Dũng", "Phạm Tiến Dũng", "ball", PicturePassword.Animal.KHI, PicturePassword.Animal.RUA),
                new Kid("Giang", "Đỗ Hương Giang", "rainbow", PicturePassword.Animal.GA, PicturePassword.Animal.VIT),
                new Kid("Hải", "Vũ Đức Hải", "boat", PicturePassword.Animal.CHIM, PicturePassword.Animal.HUOU));
        Student an = null;
        for (Kid k : kids) {
            Student s = students.save(new Student(school.getId(), c2a.getId(), k.given(), k.full(), k.avatar(),
                    new PicturePassword(k.a(), k.b())));
            if (an == null) an = s;
        }
        parentLinks.save(new ParentStudent(parent.getId(), an.getId()));
        consents.save(new ParentalConsent(an.getId(), parent.getId(), ParentController.CURRENT_TERMS_VERSION, clock.instant()));

        log.info("[dev-seed] Lớp 2A mã {} – học sinh An đăng nhập bằng MÈO → CHÓ. Người lớn: mật khẩu '{}'",
                DEMO_CLASS_CODE, DEV_PASSWORD);
    }
}
