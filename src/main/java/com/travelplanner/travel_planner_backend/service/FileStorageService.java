package com.travelplanner.travel_planner_backend.service;

import org.springframework.web.multipart.MultipartFile;

/** Stores and deletes uploaded documents (JPEG, PNG or PDF). */
public interface FileStorageService {

    StoredDocument storeDocument(MultipartFile file, String folder);

    void delete(String publicId, String resourceType);
}
