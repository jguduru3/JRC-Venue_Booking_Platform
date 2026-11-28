package in.betteranalytics.venueops.enquiries;

public enum EnquiryStage {
    NEW, CONTACTED, FOLLOW_UP, INTERESTED, WON, LOST;

    public boolean isOpen() {
        return this != WON && this != LOST;
    }

    /** Manual pipeline step. WON is only reached by confirming a booking. */
    public EnquiryStage next() {
        return switch (this) {
            case NEW -> CONTACTED;
            case CONTACTED -> FOLLOW_UP;
            case FOLLOW_UP -> INTERESTED;
            case INTERESTED, WON, LOST -> this;
        };
    }
}
