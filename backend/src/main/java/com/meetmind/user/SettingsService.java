package com.meetmind.user;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SettingsService {
    private final UserRepository users;
    private final PasswordEncoder passwords;

    public SettingsService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Transactional(readOnly = true)
    public Profile get(Long userId) { return Profile.from(user(userId)); }

    @Transactional
    public Profile updateProfile(Long userId, String email, String fullName) {
        User user = user(userId);
        String normalizedEmail = email.trim().toLowerCase();
        if (users.existsByEmailAndIdNot(normalizedEmail, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        user.updateProfile(normalizedEmail, fullName.trim());
        return Profile.from(users.save(user));
    }

    @Transactional
    public Profile updateTheme(Long userId, String theme) {
        User user = user(userId);
        try { user.updateTheme(User.Theme.valueOf(theme.toUpperCase())); }
        catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Theme must be LIGHT, DARK, or SYSTEM");
        }
        return Profile.from(users.save(user));
    }

    @Transactional
    public void updatePassword(Long userId, String currentPassword, String newPassword) {
        User user = user(userId);
        if (!passwords.matches(currentPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.updatePasswordHash(passwords.encode(newPassword));
        users.save(user);
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public record Profile(Long id, String email, String fullName, String theme, java.time.Instant createdAt) {
        static Profile from(User user) {
            return new Profile(user.getId(), user.getEmail(), user.getFullName(), user.getTheme().name(), user.getCreatedAt());
        }
    }
}
