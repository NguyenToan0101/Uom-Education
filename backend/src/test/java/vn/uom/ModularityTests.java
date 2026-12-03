package vn.uom;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Build thất bại nếu một module dùng phần nội bộ (*.internal) của module khác hoặc có vòng phụ thuộc. */
class ModularityTests {
    static final ApplicationModules MODULES = ApplicationModules.of(UomApplication.class);

    @Test
    void modulesRespectBoundaries() {
        MODULES.verify();
    }

    @Test
    void writeModuleDocumentation() {
        // Sinh sơ đồ module (PlantUML) vào target/spring-modulith-docs
        new Documenter(MODULES).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
