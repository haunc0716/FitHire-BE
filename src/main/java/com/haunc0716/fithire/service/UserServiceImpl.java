package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import com.haunc0716.fithire.exception.ForbiddenAccountException;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public User handleGoogleLogin(GoogleUserInfo googleUserInfo) {
        String normalizedEmail = googleUserInfo.email().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .map(existing -> updateExistingUser(existing, googleUserInfo))
                .orElseGet(() -> createNewUser(googleUserInfo, normalizedEmail));

        validateAccountStatus(user);
        user.setLastLoginAt(Instant.now());
        return userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public User getActiveUserOrThrow(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found."));

        validateAccountStatus(user);
        return user;
    }

    @Override
    @Transactional
    public User updateProfile(Long userId, String fullName, String avatarUrl) {
        User user = getActiveUserOrThrow(userId);
        user.setFullName(fullName.trim());
        user.setAvatarUrl(resolveAvatarUrl(avatarUrl));
        return userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> getAllUsersForAdmin() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private User createNewUser(GoogleUserInfo googleUserInfo, String normalizedEmail) {
        return User.builder()
                .googleId(googleUserInfo.googleId())
                .email(normalizedEmail)
                .fullName(resolveFullName(googleUserInfo))
                .avatarUrl(googleUserInfo.avatarUrl())
                .role(Role.USER)
                .status(UserStatus.ACTIVE)
                .build();
    }

    private User updateExistingUser(User user, GoogleUserInfo googleUserInfo) {
        if (user.getGoogleId() != null && !user.getGoogleId().equals(googleUserInfo.googleId())) {
            throw new UnauthorizedException("Unable to sign in with this Google account.");
        }

        if (user.getGoogleId() == null) {
            user.setGoogleId(googleUserInfo.googleId());
        }

        user.setFullName(resolveFullName(googleUserInfo));
        user.setAvatarUrl(googleUserInfo.avatarUrl());
        return user;
    }

    private String resolveFullName(GoogleUserInfo googleUserInfo) {
        String fullName = googleUserInfo.fullName();
        if (fullName == null || fullName.isBlank()) {
            return googleUserInfo.email();
        }
        return fullName.trim();
    }

    private String resolveAvatarUrl(String avatarUrl) {
        if (avatarUrl == null || avatarUrl.isBlank()) {
            return null;
        }
        return avatarUrl.trim();
    }

    private void validateAccountStatus(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenAccountException();
        }
    }
}
