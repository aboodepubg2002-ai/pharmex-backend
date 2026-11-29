package com.example.test1.image;






import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/uploads")
public class SignupUploadController {

    private final SignupUploadService uploadService;

    public SignupUploadController(
            SignupUploadService uploadService
    ) {
        this.uploadService = uploadService;
    }

    @PostMapping(
        value = "/signup",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, String>> uploadSignupPhotos(

            @RequestParam("idCardFront")
            MultipartFile idCardFront,

            @RequestParam("idCardBack")
            MultipartFile idCardBack,

            @RequestParam("certificate")
            MultipartFile certificate
    ) {

        Map<String, String> response =
                uploadService.uploadPhotos(
                        idCardFront,
                        idCardBack,
                        certificate
                );

        return ResponseEntity.ok(response);
    }
}

