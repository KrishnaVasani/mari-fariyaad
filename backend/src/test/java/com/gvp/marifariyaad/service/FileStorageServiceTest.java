package com.gvp.marifariyaad.service;

import com.gvp.marifariyaad.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService();
        ReflectionTestUtils.setField(fileStorageService, "uploadDir", tempDir.toString());
    }

    @Test
    void storePhoto_acceptsValidImageAndGeneratesUuidFilename() {
        MockMultipartFile photo = new MockMultipartFile(
                "photo", "leak.jpg", "image/jpeg", new byte[]{1, 2, 3, 4});
        String stored = fileStorageService.storePhoto(photo);
        assertNotNull(stored);
        assertTrue(stored.endsWith(".jpg"));
        assertTrue(Files.exists(tempDir.resolve("complaints/photos").resolve(stored)));
    }

    @Test
    void storePhoto_rejectsDisallowedMimeAndSpoofedExtension() {
        MockMultipartFile script = new MockMultipartFile(
                "photo", "evil.php", "image/jpeg", "<?php".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.storePhoto(script));

        MockMultipartFile text = new MockMultipartFile(
                "photo", "doc.txt", "text/plain", "hello".getBytes());
        assertThrows(BadRequestException.class, () -> fileStorageService.storePhoto(text));
    }

    @Test
    void storePhoto_rejectsOversizedPhoto() {
        byte[] tooBig = new byte[(10 * 1024 * 1024) + 1];
        MockMultipartFile photo = new MockMultipartFile("photo", "big.png", "image/png", tooBig);
        assertThrows(BadRequestException.class, () -> fileStorageService.storePhoto(photo));
    }
}

