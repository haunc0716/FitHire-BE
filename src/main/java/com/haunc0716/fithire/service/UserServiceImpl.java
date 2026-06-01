package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.exception.ForbiddenAccountException;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.repository.UserTagRepository;
import com.haunc0716.fithire.entity.UserTag;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    private static final String DIGITS = "0123456789";
    private static final String PASSWORD_ALPHABET = UPPERCASE + LOWERCASE + DIGITS;
    private static final int GENERATED_PASSWORD_LENGTH = 8;
    private static final Pattern PASSWORD_POLICY = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,72}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final Map<Long, CachedPasswordResetToken> passwordResetTokenCache = new ConcurrentHashMap<>();

    private final UserRepository userRepository;
    private final UserTagRepository userTagRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;
    private final EmailVerificationService emailVerificationService;

    @Override
    @Transactional
    public GoogleLoginResult handleGoogleLogin(GoogleUserInfo googleUserInfo) {
        String normalizedEmail = normalizeEmail(googleUserInfo.email());
        String googleId = googleUserInfo.googleId();

        Optional<User> existingUser = userRepository.findByGoogleId(googleId);
        if (existingUser.isEmpty()) {
            existingUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        }

        User user;
        String generatedPassword = null;
        boolean isNewUser = false;

        if (existingUser.isPresent()) {
            user = updateExistingUser(existingUser.get(), googleUserInfo);
        } else {
            generatedPassword = generateRandomPassword();
            user = createNewUser(googleUserInfo, normalizedEmail, generatedPassword);
            isNewUser = true;
        }

        validateNotBlockedOrInactive(user);
        applyGoogleVerification(user);
        user.setLastLoginAt(Instant.now());

        User savedUser = userRepository.save(user);
        return new GoogleLoginResult(savedUser, generatedPassword, isNewUser);
    }


    @Override
    @Transactional
    public RegistrationResult registerWithEmailPassword(String email, String password, String fullName) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedFullName = normalizeFullName(fullName);
        validatePasswordStrength(password);

        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Email đã tồn tại.");
        }

        User user = User.builder()
                .email(normalizedEmail)
                .fullName(normalizedFullName)
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.USER)
                .status(UserStatus.INACTIVE)
                .emailVerified(false)
                .build();

        String verificationCode = emailVerificationService.issueCode(user, true);
        User savedUser = userRepository.save(user);
        return new RegistrationResult(savedUser, verificationCode);
    }

    @Override
    @Transactional
    public User authenticateWithEmailPassword(String email, String password) {
        String normalizedEmail = normalizeEmail(email);

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Email hoặc mật khẩu không đúng."));

        validateAccountCanAccessSystem(user);

        if (!StringUtils.hasText(user.getPasswordHash()) || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Email hoặc mật khẩu không đúng.");
        }

        user.setLastLoginAt(Instant.now());
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public VerificationResult verifyEmail(String email, String code) {
        String normalizedEmail = normalizeEmail(email);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Mã xác thực đã hết hạn hoặc không hợp lệ."));

        validateNotBlockedOrInactive(user);
        emailVerificationService.verifyCodeOrThrow(user, code);
        user.setLastLoginAt(Instant.now());

        User savedUser = userRepository.save(user);
        return new VerificationResult(savedUser);
    }

    @Override
    @Transactional
    public Optional<ResendVerificationResult> resendVerificationCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        Optional<User> optionalUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (optionalUser.isEmpty()) {
            return Optional.empty();
        }

        User user = optionalUser.get();
        if (emailVerificationService.isVerified(user)) {
            return Optional.empty();
        }
        if (isBlocked(user) || isDisabled(user)) {
            return Optional.empty();
        }

        String verificationCode;
        try {
            verificationCode = emailVerificationService.issueCode(user, false);
        } catch (ApiException ex) {
            if (ex.getStatus() == HttpStatus.TOO_MANY_REQUESTS) {
                return Optional.empty();
            }
            throw ex;
        }

        User savedUser = userRepository.save(user);
        return Optional.of(new ResendVerificationResult(savedUser, verificationCode));
    }

    @Override
    @Transactional
    public User changePassword(Long userId, String oldPassword, String newPassword) {
        User user = getActiveUserOrThrow(userId);

        if (!StringUtils.hasText(user.getPasswordHash())) {
            throw new UnauthorizedException("Tài khoản này chưa có mật khẩu để đăng nhập.");
        }

        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new UnauthorizedException("Mật khẩu cũ không chính xác.");
        }

        validatePasswordStrength(newPassword);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu cũ.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        clearPasswordResetToken(user);
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public Optional<PasswordResetTokenIssue> issuePasswordResetToken(String email) {
        String normalizedEmail = normalizeEmail(email);

        Optional<User> optionalUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (optionalUser.isEmpty()) {
            return Optional.empty();
        }

        User user = optionalUser.get();
        if (!emailVerificationService.isVerified(user)) {
            return Optional.empty();
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            return Optional.empty();
        }

        Instant now = Instant.now();
        String rawToken = resolveReusablePasswordResetToken(user, now);
        if (rawToken == null) {
            rawToken = generateRawToken();
            Instant expiresAt = now.plus(authProperties.getPasswordResetTokenExpirationMinutes(), ChronoUnit.MINUTES);
            user.setPasswordResetTokenHash(hashToken(rawToken));
            user.setPasswordResetExpiresAt(expiresAt);
            passwordResetTokenCache.put(user.getId(), new CachedPasswordResetToken(rawToken, expiresAt));
            userRepository.save(user);
        }

        return Optional.of(new PasswordResetTokenIssue(user, rawToken));
    }

    @Override
    @Transactional
    public User resetPassword(String token, String newPassword) {
        validatePasswordStrength(newPassword);

        User user = userRepository.findByPasswordResetTokenHash(hashToken(token))
                .orElseThrow(() -> new UnauthorizedException("Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn."));

        Instant expiresAt = user.getPasswordResetExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(Instant.now())) {
            clearPasswordResetToken(user);
            userRepository.save(user);
            throw new UnauthorizedException("Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        clearPasswordResetToken(user);
        return userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public User getActiveUserOrThrow(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy người dùng."));

        validateAccountCanAccessSystem(user);
        return user;
    }

    @Override
    @Transactional
    public User updateProfile(Long userId, String fullName, String avatarUrl) {
        User user = getActiveUserOrThrow(userId);
        user.setFullName(normalizeFullName(fullName));
        user.setAvatarUrl(resolveAvatarUrl(avatarUrl));
        return userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> getAllUsersForAdmin() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserByIdForAdmin(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng."));
    }

    @Override
    @Transactional
    public User updateUserStatusForAdmin(Long actorUserId, Long targetUserId, UserStatus status) {
        if (status == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Trạng thái tài khoản không hợp lệ.");
        }

        if (actorUserId != null && actorUserId.equals(targetUserId) && status != UserStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Không thể tự khóa hoặc vô hiệu hóa chính tài khoản admin.");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng."));
        user.setStatus(status);
        return userRepository.save(user);
    }

    private User createNewUser(GoogleUserInfo googleUserInfo, String normalizedEmail, String rawPassword) {
        return User.builder()
                .googleId(googleUserInfo.googleId())
                .email(normalizedEmail)
                .fullName(resolveFullName(googleUserInfo))
                .avatarUrl(googleUserInfo.avatarUrl())
                .passwordHash(passwordEncoder.encode(rawPassword))
                .emailVerified(true)
                .role(Role.USER)
                .status(UserStatus.ACTIVE)
                .build();
    }

    private User updateExistingUser(User user, GoogleUserInfo googleUserInfo) {
        if (user.getGoogleId() != null && !user.getGoogleId().equals(googleUserInfo.googleId())) {
            throw new UnauthorizedException("Không thể đăng nhập với tài khoản Google này.");
        }

        if (user.getGoogleId() == null) {
            user.setGoogleId(googleUserInfo.googleId());
        }

        user.setFullName(resolveFullName(googleUserInfo));
        user.setAvatarUrl(googleUserInfo.avatarUrl());
        return user;
    }

    private void applyGoogleVerification(User user) {
        user.setEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerificationCodeHash(null);
        user.setEmailVerificationExpiresAt(null);
        user.setEmailVerificationAttempts(0);
        user.setLastVerificationSentAt(null);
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

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email là bắt buộc.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Họ và tên là bắt buộc.");
        }
        return fullName.trim();
    }

    private void validateNotBlockedOrInactive(User user) {
        if (isBlocked(user) || isDisabled(user)) {
            throw new ForbiddenAccountException();
        }
    }

    private boolean isBlocked(User user) {
        return user.getStatus() == UserStatus.BLOCKED;
    }

    private boolean isDisabled(User user) {
        return user.getStatus() == UserStatus.INACTIVE && Boolean.TRUE.equals(user.getEmailVerified());
    }

    private void validateAccountCanAccessSystem(User user) {
        validateNotBlockedOrInactive(user);
        if (!emailVerificationService.isVerified(user)) {
            throw new UnauthorizedException("Email chưa được xác thực.");
        }
    }

    private void validatePasswordStrength(String password) {
        if (password == null || !PASSWORD_POLICY.matcher(password).matches()) {
            throw new IllegalArgumentException(
                    "Mật khẩu phải từ 8 đến 72 ký tự và bao gồm chữ hoa, chữ thường và chữ số."
            );
        }
    }

    private String generateRandomPassword() {
        char[] passwordChars = new char[GENERATED_PASSWORD_LENGTH];
        passwordChars[0] = randomChar(UPPERCASE);
        passwordChars[1] = randomChar(LOWERCASE);
        passwordChars[2] = randomChar(DIGITS);

        for (int i = 3; i < GENERATED_PASSWORD_LENGTH; i++) {
            passwordChars[i] = randomChar(PASSWORD_ALPHABET);
        }

        shuffle(passwordChars);
        return new String(passwordChars);
    }

    private char randomChar(String source) {
        return source.charAt(SECURE_RANDOM.nextInt(source.length()));
    }

    private void shuffle(char[] data) {
        for (int i = data.length - 1; i > 0; i--) {
            int j = SECURE_RANDOM.nextInt(i + 1);
            char temp = data[i];
            data[i] = data[j];
            data[j] = temp;
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.");
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes()));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể hash token đặt lại mật khẩu.", ex);
        }
    }

    private void clearPasswordResetToken(User user) {
        user.setPasswordResetTokenHash(null);
        user.setPasswordResetExpiresAt(null);
        if (user.getId() != null) {
            passwordResetTokenCache.remove(user.getId());
        }
    }

    private String resolveReusablePasswordResetToken(User user, Instant now) {
        Instant expiresAt = user.getPasswordResetExpiresAt();
        if (expiresAt == null || !expiresAt.isAfter(now) || !StringUtils.hasText(user.getPasswordResetTokenHash())) {
            return null;
        }

        if (user.getId() == null) {
            return null;
        }

        CachedPasswordResetToken cachedToken = passwordResetTokenCache.get(user.getId());
        if (cachedToken == null || !cachedToken.isValidAt(now)) {
            passwordResetTokenCache.remove(user.getId());
            return null;
        }

        if (!hashToken(cachedToken.rawToken()).equals(user.getPasswordResetTokenHash())) {
            passwordResetTokenCache.remove(user.getId());
            return null;
        }

        return cachedToken.rawToken();
    }

    private record CachedPasswordResetToken(String rawToken, Instant expiresAt) {
        private boolean isValidAt(Instant at) {
            return expiresAt != null && expiresAt.isAfter(at);
        }
    }
}
