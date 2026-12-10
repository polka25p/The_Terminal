package ua.terminal.bot.view;

/**
 * Utility for escaping special HTML characters before sending user-supplied content
 * in Telegram HTML parse mode.
 */
public final class HtmlEscaper {
    private HtmlEscaper() {
    }

    /**
     * Escapes {@code &}, {@code <}, {@code >}, and {@code "} for safe rendering in Telegram HTML text and attributes.
     *
     * @param text raw text to escape, or {@code null}
     * @return the HTML-escaped string, or an empty string if {@code text} is {@code null}
     */
    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
