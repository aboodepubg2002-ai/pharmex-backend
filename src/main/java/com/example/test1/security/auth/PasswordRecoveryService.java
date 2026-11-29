package com.example.test1.security.auth;

import com.example.test1.email.EmailService;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * Issues password-reset codes. It is intentionally separate from email signup verification.
 * The public HTTP response must not reveal whether the email exists.
 */
@Service
public class PasswordRecoveryService {

    private static final Logger log =
            LoggerFactory.getLogger(PasswordRecoveryService.class);

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);
    private static final Duration COOLDOWN = Duration.ofSeconds(60);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    // One explicit constructor: Spring injects the dependencies automatically.
    public PasswordRecoveryService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void requestResetCode(String email) {
        log.info("DAWAKOM_RESET: requestResetCode reached");

        // No addresses, codes, hashes or credentials are printed in the logs.
        if (email == null || email.isBlank()) {
            log.debug("DAWAKOM_RESET: email is empty; no message sent");
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        var account = userAccountRepository.findForPasswordReset(normalizedEmail);

        if (account.isEmpty()) {
            log.debug("DAWAKOM_RESET: account not found; no message sent");
            return;
        }

        UserAccount user = account.get();
        if (!user.isEmailVerified()) {
            log.debug("DAWAKOM_RESET: account not email-verified; no message sent");
            return;
        }

        Instant now = Instant.now();
        Instant lastSentAt = user.getPasswordResetLastSentAt();

        if (lastSentAt != null && now.isBefore(lastSentAt.plus(COOLDOWN))) {
            long remaining = Duration.between(now, lastSentAt.plus(COOLDOWN)).toSeconds();
            log.debug("DAWAKOM_RESET: resend cooldown active ({} seconds remaining)", remaining);
            return;
        }

        // Preserve leading zeros: OTP is a String, exactly six digits.
        String code = String.format(
                Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000)
        );

        user.setPasswordResetCodeHash(passwordEncoder.encode(code));
        user.setPasswordResetCodeExpiresAt(now.plus(CODE_VALIDITY));
        user.setPasswordResetLastSentAt(now);
        user.setPasswordResetAttempts(0);
        // A new OTP invalidates any older reset authorization.
        user.setPasswordResetTokenHash(null);
        user.setPasswordResetTokenExpiresAt(null);

        userAccountRepository.save(user);
        log.info("DAWAKOM_RESET: reset-code state saved; contacting mail sender");

        // If SMTP throws a runtime MailException, the transaction rolls back.
        // SMTP acceptance does not guarantee final inbox delivery.
        emailService.sendPasswordResetCode(user.getEmail(), code);
        log.info("DAWAKOM_RESET: mail sender accepted the request");
    }


    /**
     * Step 2 - Verify the email OTP, then issue a single-use reset token.
     * The caller must not log or disclose this token.
     */
    @Transactional
    public Optional<String> verifyResetCode(String email, String code) {
        if (email == null || email.isBlank()
                || code == null || !code.matches("[0-9]{6}")) {
            return Optional.empty();
        }

        var account = userAccountRepository.findForPasswordReset(email.trim());
        if (account.isEmpty()) {
            return Optional.empty();
        }

        UserAccount user = account.get();
        Instant now = Instant.now();
        String codeHash = user.getPasswordResetCodeHash();
        Instant codeExpiresAt = user.getPasswordResetCodeExpiresAt();

        if (!user.isEmailVerified()
                || codeHash == null
                || codeExpiresAt == null
                || !now.isBefore(codeExpiresAt)
                || user.getPasswordResetAttempts() >= 5) {
            return Optional.empty();
        }

        if (!passwordEncoder.matches(code, codeHash)) {
            user.setPasswordResetAttempts(user.getPasswordResetAttempts() + 1);
            // Transaction commits failed attempt count even if returning empty.
            return Optional.empty();
        }

        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String resetToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        user.setPasswordResetTokenHash(sha256Hex(resetToken));
        user.setPasswordResetTokenExpiresAt(now.plus(Duration.ofMinutes(10)));
        // The OTP can no longer be reused.
        user.setPasswordResetCodeHash(null);
        user.setPasswordResetCodeExpiresAt(null);
        user.setPasswordResetAttempts(0);

        return Optional.of(resetToken);
    }

    /**
     * Step 3 - Change password only for a valid, unexpired one-time reset token.
     * Returns false for invalid input and invalid/expired tokens.
     */
    @Transactional
    public boolean resetPassword(String email, String resetToken, String newPassword) {
        if (email == null || email.isBlank()
                || resetToken == null || resetToken.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            return false;
        }

        // Compatible with BCrypt's 72-byte maximum password input.
        int passwordLength = newPassword.getBytes(StandardCharsets.UTF_8).length;
        if (passwordLength < 8 || passwordLength > 72) {
            return false;
        }

        var account = userAccountRepository.findForPasswordReset(email.trim());
        if (account.isEmpty()) {
            return false;
        }

        UserAccount user = account.get();
        String savedHash = user.getPasswordResetTokenHash();
        Instant expiry = user.getPasswordResetTokenExpiresAt();

        if (!user.isEmailVerified() || savedHash == null || expiry == null
                || !Instant.now().isBefore(expiry)) {
            return false;
        }

        byte[] expectedHash = savedHash.getBytes(StandardCharsets.US_ASCII);
        byte[] receivedHash = sha256Hex(resetToken).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expectedHash, receivedHash)) {
            return false;
        }

        // Spring Security's existing encoder; NEVER store raw passwords.
        user.setPassword(passwordEncoder.encode(newPassword));
        // Single use: invalidate both token and any remaining OTP.
        user.setPasswordResetTokenHash(null);
        user.setPasswordResetTokenExpiresAt(null);
        user.setPasswordResetCodeHash(null);
        user.setPasswordResetCodeExpiresAt(null);
        user.setPasswordResetAttempts(0);

        return true;
    }

    private String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
