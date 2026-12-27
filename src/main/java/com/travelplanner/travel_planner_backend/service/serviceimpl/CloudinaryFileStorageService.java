package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.service.FileStorageService;
import com.travelplanner.travel_planner_backend.service.StoredDocument;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Stores validated documents in Cloudinary. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryFileStorageService implements FileStorageService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "application/pdf");

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G'};
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F'};

    private final Cloudinary cloudinary;

    @Override
    public StoredDocument storeDocument(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Document file is required");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new BadRequestException("Only JPEG, PNG and PDF files are allowed");
        }
        if (!matchesDeclaredType(file, contentType)) {
            throw new BadRequestException("File content does not match its declared type");
        }

        // Upload PDFs as "raw" to avoid Cloudinary's default blocked-PDF-as-image delivery restriction.
        boolean isPdf = "application/pdf".equals(contentType);
        String resourceType = isPdf ? "raw" : "image";
        String publicId = "travel-planner/" + folder + "/" + UUID.randomUUID() + (isPdf ? ".pdf" : "");

        // TODO(security): consider Cloudinary 'authenticated' delivery type with short-lived
        //  signed URLs for sensitive NIC/BR documents.
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "resource_type", resourceType,
                            "overwrite", false));
            String secureUrl = (String) result.get("secure_url");
            String returnedPublicId = result.get("public_id") != null
                    ? (String) result.get("public_id")
                    : publicId;
            return new StoredDocument(secureUrl, returnedPublicId, resourceType);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to upload file to Cloudinary", e);
        }
    }

    @Override
    public void delete(String publicId, String resourceType) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        String type = resourceType == null || resourceType.isBlank() ? "image" : resourceType;
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", type));
        } catch (IOException | RuntimeException e) {
            log.warn("Failed to delete Cloudinary document {} (resource_type={})",
                    publicId, type, e);
        }
    }

    private boolean matchesDeclaredType(MultipartFile file, String contentType) {
        byte[] expected = switch (contentType) {
            case "image/jpeg" -> JPEG_MAGIC;
            case "image/png" -> PNG_MAGIC;
            default -> PDF_MAGIC;
        };
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(expected.length);
            return Arrays.equals(header, expected);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read file", e);
        }
    }
}
