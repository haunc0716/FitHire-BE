package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.UserStatus;
import java.util.List;
import java.util.Optional;

public interface UserService {

    GoogleLoginResult handleGoogleLogin(GoogleUserInfo googleUserInfo);

    RegistrationResult registerWithEmailPassword(String email, String password, String fullName);

    User authenticateWithEmailPassword(String email, String password);

    VerificationResult verifyEmail(String email, String code);

    Optional<ResendVerificationResult> resendVerificationCode(String email);

    User changePassword(Long userId, String oldPassword, String newPassword);

    Optional<PasswordResetTokenIssue> issuePasswordResetToken(String email);

    User resetPassword(String token, String newPassword);

    User getActiveUserOrThrow(Long userId);

    User updateProfile(Long userId, String fullName, String avatarUrl);

    List<User> getAllUsersForAdmin();

    User getUserByIdForAdmin(Long userId);

    User updateUserStatusForAdmin(Long actorUserId, Long targetUserId, UserStatus status);

    record GoogleLoginResult(User user, String generatedPassword, String verificationCode) {
    }

    record RegistrationResult(User user, String verificationCode) {
    }

    record VerificationResult(User user) {
    }

    record ResendVerificationResult(User user, String verificationCode) {
    }

    record PasswordResetTokenIssue(User user, String rawToken) {
    }
}
