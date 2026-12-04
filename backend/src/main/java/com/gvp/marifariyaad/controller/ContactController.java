package com.gvp.marifariyaad.controller;

import com.gvp.marifariyaad.dto.ApiMessageResponse;
import com.gvp.marifariyaad.dto.ContactRequest;
import com.gvp.marifariyaad.entity.ContactInquiry;
import com.gvp.marifariyaad.repository.ContactInquiryRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contact")
@RequiredArgsConstructor
public class ContactController {

    private final ContactInquiryRepository contactInquiryRepository;

    @PostMapping
    public ResponseEntity<ApiMessageResponse> submit(@Valid @RequestBody ContactRequest request) {
        ContactInquiry inquiry = ContactInquiry.builder()
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .subject(request.getSubject().trim())
                .message(request.getMessage().trim())
                .build();
        contactInquiryRepository.save(inquiry);
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                "Your inquiry has been submitted to the Estate Office. We will contact you shortly."));
    }
}

