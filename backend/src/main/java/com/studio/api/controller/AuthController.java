package com.studio.api.controller;

import com.studio.api.dto.AuthData.*;
import com.studio.api.service.AuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login") @SecurityRequirements
    Tokens login(@Valid @RequestBody Login input, HttpServletRequest request) {
        return auth.login(input, request.getRemoteAddr());
    }
    @PostMapping("/refresh") @SecurityRequirements
    Tokens refresh(@Valid @RequestBody Refresh input) { return auth.refresh(input.refreshToken()); }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT) @SecurityRequirements
    void logout(@Valid @RequestBody Refresh input) { auth.logout(input.refreshToken()); }
    @GetMapping("/me")
    User me(@AuthenticationPrincipal User user) { return user; }
    @PostMapping("/password")
    Tokens change(@AuthenticationPrincipal User user, @Valid @RequestBody PasswordChange input) {
        return auth.change(user, input);
    }
}
