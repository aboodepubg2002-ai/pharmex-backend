package com.example.test1.security;



import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.test1.email.EmailService;
import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

// أضف import الخاص بـ Roles من مشروعك.

@Component
@ConditionalOnProperty(
        name = "app.bootstrap-admin.enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class AdminInitializer implements CommandLineRunner {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final String email;
    private final String password;

    public AdminInitializer(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            @Value("${app.bootstrap-admin.email}") String email,
            @Value("${app.bootstrap-admin.password}") String password
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {

        System.out.println("ADMIN INIT: started");

    boolean adminExists =
            userAccountRepository.existsByRole(Roles.ADMIN);

    System.out.println("ADMIN INIT: adminExists = " + adminExists);

    if (adminExists) {
        System.out.println("ADMIN INIT: skipped");
        return;
    }

        // لا ننشئ أدمن إضافياً ولا نغيّر كلمة مرور أدمن موجود.
        if (userAccountRepository.existsByRole(Roles.ADMIN)) {
            return;
        }

        if (email == null || email.isBlank()
                || password == null || password.isBlank()) {

            throw new IllegalStateException(
                    "يجب تحديد إيميل وكلمة مرور حساب الأدمن"
            );
        }

        String adminEmail = email.trim();

        // لا نرقّي حساباً موجوداً بشكل تلقائي.
        if (userAccountRepository.existsByEmail(adminEmail)) {
            throw new IllegalStateException(
                    "الإيميل مستخدم مسبقاً؛ اختر إيميلاً خاصاً بالأدمن"
            );
        }

        String code = String.format(
                Locale.ROOT,
                "%06d",
                RANDOM.nextInt(100_000)
        );

        UserAccount admin = UserAccount.builder()
                .email(adminEmail)
                .password(passwordEncoder.encode(password))
                .role(Roles.ADMIN)
                .emailVerified(false)
                .verificationCodeHash(passwordEncoder.encode(code))
                .verificationCodeExpiresAt(
                        Instant.now().plus(10, ChronoUnit.MINUTES)
                )
                .verificationAttempts(0)
                .build();

        userAccountRepository.saveAndFlush(admin);

        emailService.sendEmail(
                adminEmail,
                "تأكيد حساب إدارة دواؤكم",
                "رمز تأكيد حسابك هو: " + code
                        + "\nصالح لمدة 10 دقائق."
        );
    }
}
