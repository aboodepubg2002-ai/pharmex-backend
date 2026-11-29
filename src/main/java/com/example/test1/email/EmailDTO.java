package com.example.test1.email;

public class EmailDTO {
    public record VerifyEmailRequest(String email, String code) {}
}
