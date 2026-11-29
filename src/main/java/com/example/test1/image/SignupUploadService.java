
package com.example.test1.image;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SignupUploadService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final String PREFIX = "private:signup/";

    @Value("${app.upload.private-dir}")
    private String uploadDirectory;

    // ==========================================
    // UPLOAD ALL THREE IMAGES
    // ==========================================

    public Map<String, String> uploadPhotos(
            MultipartFile idCardFront,
            MultipartFile idCardBack,
            MultipartFile certificate
    ) {

        List<Path> savedFiles = new ArrayList<>();

        try {
            String frontRef = savePhoto(
                    idCardFront, savedFiles
            );

            String backRef = savePhoto(
                    idCardBack, savedFiles
            );

            String certificateRef = savePhoto(
                    certificate, savedFiles
            );

            return Map.of(
                "idCardFrontImageUrl", frontRef,
                "idCardBackImageUrl", backRef,
                "professionalLicenseOrcertificateImageUrl",
                certificateRef
            );

        } catch (IOException | RuntimeException exception) {

            // Delete files from a partially failed upload
            for (Path path : savedFiles) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            }

            if (exception instanceof ResponseStatusException error) {
                throw error;
            }

            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to store verification photos",
                exception
            );
        }
    }

    // ==========================================
    // SAVE ONE IMAGE
    // ==========================================

    private String savePhoto(
            MultipartFile file,
            List<Path> savedFiles
    ) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Image is required"
            );
        }

        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "Image exceeds 5MB"
            );
        }

        byte[] bytes = file.getBytes();

        String extension = detectImageExtension(bytes);

        Path directory = Path.of(uploadDirectory)
                .toAbsolutePath()
                .normalize();

        Files.createDirectories(directory);

        String fileName =
                UUID.randomUUID() + "." + extension;

        Path destination = directory.resolve(fileName);

        Files.write(
                destination,
                bytes,
                StandardOpenOption.CREATE_NEW
        );

        savedFiles.add(destination);

        // This is a private storage reference,
        // not a publicly accessible image URL.
        return PREFIX + fileName;
    }

    // ==========================================
    // VALIDATE IMAGE SIGNATURE
    // ==========================================

    private String detectImageExtension(byte[] bytes) {

        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {

            return "jpg";
        }

        byte[] pngSignature = {
                (byte) 0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A
        };

        if (bytes.length >= 8) {
            boolean isPng = true;

            for (int i = 0; i < 8; i++) {
                if (bytes[i] != pngSignature[i]) {
                    isPng = false;
                    break;
                }
            }

            if (isPng) {
                return "png";
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only JPEG and PNG images are supported"
        );
    }

    // ==========================================
    // VALIDATE REFERENCES BEFORE SIGNUP
    // ==========================================

    public void validatePhotoReferences(
            String front,
            String back,
            String certificate
    ) {

        Set<String> uniqueRefs = new HashSet<>();

        for (String ref : new String[]{front, back, certificate}) {

            if (ref == null ||
                    !ref.matches(
                        "private:signup/[a-f0-9-]{36}\\.(jpg|png)"
                    )) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image reference"
                );
            }

            if (!uniqueRefs.add(ref)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Duplicate image reference"
                );
            }

            String fileName = ref.substring(PREFIX.length());

            Path directory = Path.of(uploadDirectory)
                    .toAbsolutePath()
                    .normalize();

            Path storedFile = directory
                    .resolve(fileName)
                    .normalize();

            if (!storedFile.startsWith(directory)
                    || !Files.isRegularFile(storedFile)) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Uploaded image not found"
                );
            }
        }
    }
}
