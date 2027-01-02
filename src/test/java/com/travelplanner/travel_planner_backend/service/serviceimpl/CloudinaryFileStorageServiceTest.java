package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.service.StoredDocument;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class CloudinaryFileStorageServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1'};

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    private CloudinaryFileStorageService storage;

    @BeforeEach
    void setUp() {
        lenient().when(cloudinary.uploader()).thenReturn(uploader);
        storage = new CloudinaryFileStorageService(cloudinary);
    }

    @Test
    void uploadsJpegAndPngAsImageResourceType() throws IOException {
        when(uploader.upload(any(byte[].class), anyMap())).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> options = invocation.getArgument(1);
            String publicId = (String) options.get("public_id");
            return Map.of(
                    "secure_url", "https://res.cloudinary.com/test/image/upload/" + publicId + ".jpg",
                    "public_id", publicId);
        });

        StoredDocument jpg = storage.storeDocument(
                new MockMultipartFile("f", "../../evil.jpg", "image/jpeg", JPEG), "nic");
        StoredDocument png = storage.storeDocument(
                new MockMultipartFile("f", "back.png", "image/png", PNG), "nic");

        assertTrue(jpg.publicId().startsWith("travel-planner/nic/"));
        assertFalse(jpg.publicId().contains("evil"));
        assertEquals("image", jpg.resourceType());
        assertTrue(jpg.url().startsWith("https://res.cloudinary.com/"));

        assertTrue(png.publicId().startsWith("travel-planner/nic/"));
        assertEquals("image", png.resourceType());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(JPEG), optionsCaptor.capture());
        assertEquals("image", optionsCaptor.getValue().get("resource_type"));
        assertEquals(false, optionsCaptor.getValue().get("overwrite"));
    }

    @Test
    void uploadsPdfAsRawResourceTypeWithPdfExtension() throws IOException {
        when(uploader.upload(eq(PDF), anyMap())).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> options = invocation.getArgument(1);
            String publicId = (String) options.get("public_id");
            return Map.of(
                    "secure_url", "https://res.cloudinary.com/test/raw/upload/" + publicId,
                    "public_id", publicId);
        });

        StoredDocument doc = storage.storeDocument(
                new MockMultipartFile("f", "reg.pdf", "application/pdf", PDF), "business");

        assertTrue(doc.publicId().startsWith("travel-planner/business/"));
        assertTrue(doc.publicId().endsWith(".pdf"));
        assertEquals("raw", doc.resourceType());
        assertTrue(doc.url().endsWith(".pdf"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(PDF), optionsCaptor.capture());
        assertEquals("raw", optionsCaptor.getValue().get("resource_type"));
    }

    @Test
    void wrapsIoExceptionDuringUpload() throws IOException {
        when(uploader.upload(any(byte[].class), anyMap()))
                .thenThrow(new IOException("network error"));

        assertThrows(UncheckedIOException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "a.jpg", "image/jpeg", JPEG), "nic"));
    }

    @Test
    void rejectsMissingOrEmptyFileWithoutCallingCloudinary() {
        assertThrows(BadRequestException.class, () -> storage.storeDocument(null, "nic"));
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "a.jpg", "image/jpeg", new byte[0]), "nic"));
        verifyNoInteractions(uploader);
    }

    @Test
    void rejectsDisallowedContentTypesAndMagicByteMismatches() {
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "a.txt", "text/plain", JPEG), "nic"));
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "a.jpg", null, JPEG), "nic"));
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "fake.pdf", "application/pdf", JPEG), "business"));
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "fake.png", "image/png", PDF), "nic"));
        assertThrows(BadRequestException.class, () -> storage.storeDocument(
                new MockMultipartFile("f", "fake.jpg", "image/jpeg", "<script>".getBytes()),
                "nic"));
        verifyNoInteractions(uploader);
    }

    @Test
    void deletesCloudinaryAssetAndIgnoresBlankOrIoErrors() throws IOException {
        storage.delete(null, "image");
        storage.delete("   ", "raw");
        verifyNoInteractions(uploader);

        storage.delete("travel-planner/nic/123", "image");
        verify(uploader).destroy("travel-planner/nic/123", Map.of("resource_type", "image"));

        doThrow(new IOException("timeout"))
                .when(uploader).destroy("travel-planner/business/456.pdf", Map.of("resource_type", "raw"));
        assertDoesNotThrow(() -> storage.delete("travel-planner/business/456.pdf", "raw"));
    }
}
