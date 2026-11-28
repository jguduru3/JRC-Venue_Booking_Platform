package in.betteranalytics.venueops.common;

/** A rule of the business was broken (409/422 style). The code is stable for API clients. */
public class BusinessException extends RuntimeException {
    private final String code;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() { return code; }
}
