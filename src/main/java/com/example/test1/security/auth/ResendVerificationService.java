package com.example.test1.security.auth;

import com.example.test1.email.EmailService;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/** Re-sends the SIGNUP email verification code (not the forgot-password OTP). */
@Service
public class ResendVerificationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    // No unused AuthService dependency, and only one constructor.
    public ResendVerificationService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void resendVerificationCode(String email) {
        if (email == null || email.isBlank()) {
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Optional<UserAccount> optionalUser =
                userAccountRepository.findByEmailForResend(normalizedEmail);
        if (optionalUser.isEmpty()) {
            return;
        }

        UserAccount user = optionalUser.get();
        if (user.isEmailVerified()) {
            return;
        }

        Instant now = Instant.now();
        Instant lastSentAt = user.getVerificationLastSentAt();
        if (lastSentAt != null && now.isBefore(lastSentAt.plus(RESEND_COOLDOWN))) {
            return;
        }

        // AuthService.signUp and AuthService.verifyEmail both use SIX digits.
        String newCode = String.format(
                Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1_000_000)
        );

        user.setVerificationCodeHash(passwordEncoder.encode(newCode));
        user.setVerificationCodeExpiresAt(now.plus(CODE_VALIDITY));
        user.setVerificationAttempts(0);
        user.setVerificationLastSentAt(now);
        userAccountRepository.save(user);

        emailService.sendVerificationCode(user.getEmail(), newCode);
    }
}
