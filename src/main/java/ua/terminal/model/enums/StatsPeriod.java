package ua.terminal.model.enums;

/**
 * Time intervals used for aggregating channel and moderation statistics.
 */
public enum StatsPeriod {

    /** Statistics covering the current calendar week. */
    THIS_WEEK("За цей тиждень"),

    /** Statistics covering the previous calendar week. */
    PREV_WEEK("Минулий тиждень"),

    /** Statistics covering the current calendar month. */
    THIS_MONTH("За цей місяць"),

    /** Statistics covering the previous calendar month. */
    PREV_MONTH("Минулий місяць"),

    /** Cumulative statistics across the entire history of the platform. */
    ALL_TIME("За весь час");

    private final String label;

    StatsPeriod(String label) {
        this.label = label;
    }

    /**
     * Returns the localized display label for the statistics period button.
     *
     * @return the period display label
     */
    public String getLabel() {
        return label;
    }
}
