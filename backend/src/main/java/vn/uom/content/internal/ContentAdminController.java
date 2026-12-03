package vn.uom.content.internal;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Nhập dữ liệu kho nội dung (cây sách + yêu cầu cần đạt) – chỉ quản trị hệ thống. */
@RestController
@RequestMapping("/api/admin/content")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
class ContentAdminController {
    private final ContentImportService importer;

    ContentAdminController(ContentImportService importer) {
        this.importer = importer;
    }

    @PostMapping("/import")
    ContentImportService.ImportReport importTextbook(@Valid @RequestBody ContentImportService.ImportTextbook req) {
        return importer.importTextbook(req);
    }
}
