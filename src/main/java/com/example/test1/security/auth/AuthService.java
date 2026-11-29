package com.example.test1.security.auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.test1.email.EmailService;
import com.example.test1.image.SignupUploadService;
import com.example.test1.pharmaceutical.Pharmaceutical;
import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.pharmacy.PharmacyRepository;
import com.example.test1.security.JwtHelper;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehouse.WarehouseRepository;

import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class AuthService {
    private final WarehouseRepository warehouseRepository;
    private final PharmacyRepository pharmacyRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserAccountRepository userAccountRepository;
    private  final EmailService emailService;
    private  final SignupUploadService signupUploadService;
    private final AuthenticationManager authenticationManager;
    private final JwtHelper jwtHelper;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Transactional 
    public AuthDTO.SignUpResponse signUp(AuthDTO.SignUpRequest request){
       // التسجيل العام يسمح بصيدلية أو مستودع فقط
    if (request.role() != Roles.WAREHOUSE
            && request.role() != Roles.PHARMACY) {

        throw new IllegalArgumentException("نوع الحساب غير مسموح");
    }

    if (userAccountRepository.existsByEmail(request.email())) {
        throw new IllegalArgumentException(
                "البريد الإلكتروني مستخدم بالفعل"
        );
    }

    String verificationCode = String.format(
            Locale.ROOT,
            "%06d",
            SECURE_RANDOM.nextInt(1_000_000)
    );

    if (request.role().equals(Roles.WAREHOUSE)) {
    UserAccount userAccount = UserAccount.builder()
            .email(request.email())
            .password(passwordEncoder.encode(request.password()))
            .role(request.role())
            .emailVerified(false)
            .verificationCodeHash(
                    passwordEncoder.encode(verificationCode)
            )
            .verificationCodeExpiresAt(
                    Instant.now().plus(10, ChronoUnit.MINUTES)
            )
            .verificationAttempts(0)
            .verificationLastSentAt(Instant.now())
            .build();

            signupUploadService.validatePhotoReferences(
            request.idCardFrontImageUrl(),
            request.idCardBackImageUrl(),
            request.professionalLicenseOrcertificateImageUrl()
            );

        userAccountRepository.save(userAccount);

        
            

            Warehouse warehouse = Warehouse.builder()   
                .fullName(request.fullName())
                .warehouseName(request.facilityName())
                .address(request.address())
                .governorate(request.governorate())
                .licenseNumber(request.licenseNumber())
                .phone(request.phone())
                .idCardFrontImageUrl(request.idCardFrontImageUrl())
                .idCardBackImageUrl(request.idCardBackImageUrl())
                .professionalLicenseImageUrl(request.professionalLicenseOrcertificateImageUrl())
                .userAccount(userAccount)
                .build();

                warehouseRepository.save(warehouse);

                sendVerificationEmail(userAccount.getEmail(), verificationCode);


                return mapToResponseWarehouse(warehouse);
        }else{
            UserAccount userAccount = UserAccount.builder()
            .email(request.email())
            .password(passwordEncoder.encode(request.password()))
            .role(request.role())
            .emailVerified(false)
            .verificationCodeHash(
                    passwordEncoder.encode(verificationCode)
            )
            .verificationCodeExpiresAt(
                    Instant.now().plus(10, ChronoUnit.MINUTES)
            )
            .verificationAttempts(0)
            .verificationLastSentAt(Instant.now())
            .build();

            signupUploadService.validatePhotoReferences(
            request.idCardFrontImageUrl(),
            request.idCardBackImageUrl(),
            request.professionalLicenseOrcertificateImageUrl()
            );

        userAccountRepository.save(userAccount);


            Pharmaceutical pharmaceutical = Pharmaceutical.builder()
                .fullName(request.fullName())
                .phone(request.phone())
                .idCardFrontImageUrl(request.idCardFrontImageUrl())
                .idCardBackImageUrl(request.idCardBackImageUrl())
                .certificateImageUrl(request.professionalLicenseOrcertificateImageUrl())
                .build();

                Pharmacy pharmacy = Pharmacy.builder()
                    .pharmacyName(request.facilityName())
                    .address(request.address())
                    .governorate(request.governorate())
                    .licenseNumber(request.licenseNumber())
                    .pharmaceutical(pharmaceutical)
                    .userAccount(userAccount)
                    .build();

                    pharmacyRepository.save(pharmacy);

                    sendVerificationEmail(userAccount.getEmail(), verificationCode);

                    return mapToResponsePharmacy(pharmacy);
        }
    }


    
    


    private AuthDTO.SignUpResponse mapToResponseWarehouse(Warehouse warehouse){
        return AuthDTO.SignUpResponse.builder()
            .id(warehouse.getId())
            .fullName(warehouse.getFullName())
            .facilityName(warehouse.getWarehouseName())
            .address(warehouse.getAddress())
            .governorate(warehouse.getGovernorate())
            .licenseNumber(warehouse.getLicenseNumber())
            .email(warehouse.getUserAccount().getEmail())
            .role(warehouse.getUserAccount().getRole())
            .status(warehouse.getUserAccount().getStatus())
            .phone(warehouse.getPhone())
            .idCardFrontImageUrl(warehouse.getIdCardFrontImageUrl())
            .idCardBackImageUrl(warehouse.getIdCardBackImageUrl())
            .professionalLicenseOrcertificateImageUrl(warehouse.getProfessionalLicenseImageUrl())
            .build();
    }

    private AuthDTO.SignUpResponse mapToResponsePharmacy(Pharmacy pharmacy){
        return AuthDTO.SignUpResponse.builder()
            .id(pharmacy.getId())
            .fullName(pharmacy.getPharmaceutical().getFullName())
            .facilityName(pharmacy.getPharmacyName())
            .address(pharmacy.getAddress())
            .governorate(pharmacy.getGovernorate())
            .licenseNumber(pharmacy.getLicenseNumber())
            .email(pharmacy.getUserAccount().getEmail())
            .role(pharmacy.getUserAccount().getRole())
            .status(pharmacy.getUserAccount().getStatus())
            .phone(pharmacy.getPharmaceutical().getPhone())
            .idCardFrontImageUrl(pharmacy.getPharmaceutical().getIdCardFrontImageUrl())
            .idCardBackImageUrl(pharmacy.getPharmaceutical().getIdCardBackImageUrl())
            .professionalLicenseOrcertificateImageUrl(pharmacy.getPharmaceutical().getCertificateImageUrl())
            .build();
    }

    

    private void sendVerificationEmail(String email, String code) {

        emailService.sendEmail(
             email,
                "رمز تأكيد بريدك الإلكتروني — دواكم",
                 """
                 أهلاً بك في دواكم!

                 رمز تأكيد بريدك الإلكتروني هو: %s

                 هذا الرمز صالح لمدة 10 دقائق.
                 لا تشارك الرمز مع أي شخص.
                 """.formatted(code)
    );
    }

    @Transactional
public boolean verifyEmail(String email, String code) {

    if (email == null || code == null
            || !code.matches("[0-9]{6}")) {
        return false;
    }

    UserAccount userAccount = userAccountRepository
            .findByEmailForVerification(email)
            .orElse(null);

    if (userAccount == null || userAccount.isEmailVerified()) {
        return false;
    }

    if (userAccount.getVerificationCodeHash() == null
            || userAccount.getVerificationCodeExpiresAt() == null) {
        return false;
    }

    // لا نقبل الرمز عند انتهاء صلاحيته
    if (!Instant.now().isBefore(
            userAccount.getVerificationCodeExpiresAt())) {
        return false;
    }

    // الحد الأقصى خمس محاولات خاطئة
    if (userAccount.getVerificationAttempts() >= 6) {
        return false;
    }

    boolean correctCode = passwordEncoder.matches(
            code,
            userAccount.getVerificationCodeHash()
    );

    if (!correctCode) {
        userAccount.setVerificationAttempts(
                userAccount.getVerificationAttempts() + 1
        );

        userAccountRepository.save(userAccount);
        return false;
    }

    userAccount.setEmailVerified(true);

    // إلغاء الرمز بعد استخدامه
    userAccount.setVerificationCodeHash(null);
    userAccount.setVerificationCodeExpiresAt(null);
    userAccount.setVerificationAttempts(0);

    userAccountRepository.save(userAccount);

    return true;
}

    public  String logIn(AuthDTO.LogIn request){
        
            authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.email(), 
                request.password()
            )
        );

        UserAccount user = userAccountRepository.findByEmail(request.email()).orElseThrow(
            () -> new RuntimeException(" المستخدم غير موجود")
        );
        Map <String , Object> customClaims = new HashMap<>();
        customClaims.put("userId", user.getId());

        return jwtHelper.generateToken(customClaims, user);

        
    }

    public boolean checkEmail(String email){
        if (!userAccountRepository.existsByEmail(email)) {
            throw new RuntimeException("الايميل غير مسجل");
        }
        return userAccountRepository.existsByEmail(email);
    }

    @PreAuthorize("@utilsSecurity.isOwnerUser(#email)")

public AuthDTO.LogInResponse getLogInData(String email) {

    UserAccount user = userAccountRepository.findByEmail(email)
            .orElseThrow(() ->
                    new RuntimeException("المستخدم غير موجود")
            );

    if (user.getRole() == Roles.PHARMACY) {

        Pharmacy pharmacy = pharmacyRepository.findByUserAccount(user);

        return mapToLogInResponseData(pharmacy, user);

    } else if (user.getRole() == Roles.WAREHOUSE) {

        Warehouse warehouse = warehouseRepository.findByUserAccount(user);

        return mapToLogInResponseData(warehouse, user);

    } else if (user.getRole() == Roles.ADMIN) {

        return mapToAdminLogInResponseData(user);
    }

    throw new IllegalStateException(
            "نوع الحساب غير مدعوم"
    );
}

private AuthDTO.LogInResponse mapToAdminLogInResponseData(
        UserAccount user
) {
    return AuthDTO.LogInResponse.builder()
        .id(user.getId())
        .email(user.getEmail())
        .role(user.getRole().name())
        .build();
}
        
    

    private AuthDTO.LogInResponse mapToLogInResponseData(Pharmacy pharmacy ,UserAccount userAccount){
        return AuthDTO.LogInResponse.builder()
            .id(pharmacy.getId())
            .email(userAccount.getEmail())
            .phone(pharmacy.getPharmaceutical().getPhone())
            .role(userAccount.getRole().name())
            .build();
    }

     private AuthDTO.LogInResponse mapToLogInResponseData(Warehouse warehouse ,UserAccount userAccount){
        return AuthDTO.LogInResponse.builder()
            .id(warehouse.getId())
            .email(userAccount.getEmail())
            .phone(warehouse.getPhone())
            .role(userAccount.getRole().name())
            .build();
    }

}
