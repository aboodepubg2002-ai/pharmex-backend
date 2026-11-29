package com.example.test1.image;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/admin/verification-images")
public class AdminSignupDocumentController {

    private static final Pattern FILE_NAME_PATTERN =
            Pattern.compile(
                "^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-" +
                "[a-f0-9]{4}-[a-f0-9]{12}\\.(jpg|png)$"
            );

    @Value("${app.upload.private-dir}")
    private String uploadDirectory;

    @GetMapping("/{fileName}")
    public ResponseEntity<byte[]> getImage(
            @PathVariable String fileName
    ) {

        // Validate file name to prevent path traversal
        if (!FILE_NAME_PATTERN.matcher(fileName).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image filename"
            );
        }

        Path directory = Path.of(uploadDirectory)
                .toAbsolutePath()
                .normalize();

        Path imagePath = directory
                .resolve(fileName)
                .normalize();

        if (!imagePath.startsWith(directory)
                || !Files.isRegularFile(
                    imagePath,
                    LinkOption.NOFOLLOW_LINKS
                )) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image not found"
            );
        }

        MediaType contentType = fileName.endsWith(".png")
                ? MediaType.IMAGE_PNG
                : MediaType.IMAGE_JPEG;

        try {
            byte[] imageBytes = Files.readAllBytes(imagePath);

            return ResponseEntity.ok()
                    .contentType(contentType)
                    .cacheControl(CacheControl.noStore())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(imageBytes);

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to read image",
                    exception
            );
        }
    }
}

