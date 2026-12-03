package vn.uom.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import vn.uom.identity.internal.AuthDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    @GetMapping("/picture-set")
    List<AnimalOption> pictureSet() {
        return auth.pictureSet();
    }

    @GetMapping("/classes/{classCode}/roster")
    ClassRoster roster(@PathVariable String classCode, HttpServletRequest http) {
        return auth.roster(classCode, http.getRemoteAddr());
    }

    @PostMapping("/student/picture-login")
    StudentLoginResponse pictureLogin(@Valid @RequestBody PictureLoginRequest req, HttpServletRequest http) {
        return auth.pictureLogin(req, http.getRemoteAddr());
    }

    @PostMapping("/student/qr-login")
    StudentLoginResponse qrLogin(@Valid @RequestBody QrLoginRequest req, HttpServletRequest http) {
        return auth.qrLogin(req, http.getRemoteAddr());
    }

    @PostMapping("/login")
    AdultLoginResponse login(@Valid @RequestBody AdultLoginRequest req, HttpServletRequest http) {
        return auth.adultLogin(req, http.getRemoteAddr());
    }
}
