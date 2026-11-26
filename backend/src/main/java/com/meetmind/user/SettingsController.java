package com.meetmind.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsService settings;

    public SettingsController(SettingsService settings) { this.settings = settings; }

    @GetMapping
    public SettingsService.Profile get(Authentication authentication) { return settings.get(userId(authentication)); }

    @PutMapping("/profile")
    public SettingsService.Profile updateProfile(Authentication authentication, @Valid @RequestBody ProfileUpdate update) {
        return settings.updateProfile(userId(authentication), update.email(), update.fullName());
    }

    @PatchMapping("/theme")
    public SettingsService.Profile updateTheme(Authentication authentication, @Valid @RequestBody ThemeUpdate update) {
        return settings.updateTheme(userId(authentication), update.theme());
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePassword(Authentication authentication, @Valid @RequestBody PasswordUpdate update) {
        settings.updatePassword(userId(authentication), update.currentPassword(), update.newPassword());
    }

    private Long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage settings");
        }
        return id;
    }

    public record ProfileUpdate(@NotBlank @Email @Size(max = 190) String email,
                                @NotBlank @Size(max = 120) String fullName) {}
    public record ThemeUpdate(@NotBlank String theme) {}
    public record PasswordUpdate(@NotBlank String currentPassword,
                                 @NotBlank @Size(min = 8, max = 72) String newPassword) {}
}
