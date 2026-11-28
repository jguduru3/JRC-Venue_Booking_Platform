package in.betteranalytics.venueops.integration;

import org.springframework.stereotype.Component;

/** Stand-in returning predictable URLs. Replace with a GCS implementation in prod. */
@Component
public class LocalStorageService implements StorageService {
    @Override
    public UploadUrl signedUpload(String key, String contentType) {
        return new UploadUrl(key, "http://localhost:8080/local-uploads/" + key, "PUT");
    }

    @Override
    public String signedDownload(String key) {
        return "http://localhost:8080/local-uploads/" + key;
    }
}
