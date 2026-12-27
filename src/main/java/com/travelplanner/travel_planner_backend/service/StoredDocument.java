package com.travelplanner.travel_planner_backend.service;

/** Metadata for a document stored in an external file store (e.g. Cloudinary). */
public record StoredDocument(
        String url,
        String publicId,
        String resourceType
) {
}
