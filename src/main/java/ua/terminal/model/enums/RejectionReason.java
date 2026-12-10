package ua.terminal.model.enums;

/**
 * Predefined reasons a moderator can select when rejecting a pending post submission.
 */
public enum RejectionReason {

    /** Submission duplicates content that was already published. */
    DUPLICATE("Дублікат / Вже було"),

    /** Submission does not match the channel's technical scope. */
    OFF_TOPIC("Не по темі каналу"),

    /** Submission lacks a verifiable source link or supporting reference. */
    NO_SOURCE("Немає джерела / Неперевірено"),

    /** Submission has poor formatting or insufficient technical detail. */
    LOW_QUALITY("Погане оформлення / Мало деталей");

    private final String label;

    RejectionReason(String label) {
        this.label = label;
    }

    /**
     * Returns the localized human-readable description shown to moderators and authors.
     *
     * @return the rejection reason label
     */
    public String getLabel() {
        return label;
    }
}
