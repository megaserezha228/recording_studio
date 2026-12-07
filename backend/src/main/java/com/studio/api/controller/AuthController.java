package com.studio.api.controller;

import com.studio.api.dto.Accounts.*;
import com.studio.api.domain.StudioTypes.Role;
import com.studio.api.service.AuthService;
import com.studio.api.security.Current;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public record AuthController(AuthService auth, @Value("${app.minutes}") int minutes) {
    private void swaggerCookie(HttpServletResponse response, HttpServletRequest request, String token) {
        ResponseCookie cookie = ResponseCookie.from("studio_docs", token).httpOnly(true)
                .secure(request.isSecure()).sameSite("Strict").path("/")
                .maxAge(token.isEmpty() ? 0 : minutes * 60L).build();
        response.addHeader("Set-Cookie", cookie.toString());
    }
    private Session signedIn(Session session, HttpServletRequest req, HttpServletResponse res) {
        boolean allowed = session.user().role() == Role.ADMIN && !session.user().temporary();
        swaggerCookie(res, req, allowed ? session.accessToken() : "");
        return session;
    }
    @PostMapping("/login")
    public Session login(@Valid @RequestBody Login input, HttpServletRequest req, HttpServletResponse res) {
        Session session = auth.login(input);
        return input.clientType() == ClientType.NATIVE ? session : signedIn(session, req, res);
    }
    @PostMapping("/refresh")
    public Session refresh(@Valid @RequestBody Token token, HttpServletRequest req, HttpServletResponse res) {
        Session session = auth.refresh(token);
        return token.clientType() == ClientType.NATIVE ? session : signedIn(session, req, res);
    }
    @PostMapping("/logout")
    public void logout(@Valid @RequestBody Token token, HttpServletRequest req, HttpServletResponse res) {
        auth.logout(token);
        swaggerCookie(res, req, "");
    }
    @GetMapping("/me")
    public Profile me() {
        return Current.user();
    }
    @PostMapping("/password")
    public void password(@Valid @RequestBody Password input) {
        auth.change(input);
    }
}
