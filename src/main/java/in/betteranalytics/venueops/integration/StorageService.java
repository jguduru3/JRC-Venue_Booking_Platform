package in.betteranalytics.venueops.integration;

/** Port for file uploads (issue photos, documents). Production: GCS V4 signed URLs, bucket per environment. */
public interface StorageService {
    record UploadUrl(String key, String url, String method) {}

    UploadUrl signedUpload(String key, String contentType);

    String signedDownload(String key);
}
