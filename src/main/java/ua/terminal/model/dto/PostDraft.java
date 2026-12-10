package ua.terminal.model.dto;

import ua.terminal.model.enums.PostCategory;

/**
 * Immutable in-memory data transfer object representing an ongoing post creation draft.
 * Holds conversational state data until final user confirmation and persistence.
 *
 * @param authorTelegramId unique Telegram identifier of the author
 * @param category         selected publication topic category
 * @param title            headline of the draft publication
 * @param content          main body text of the draft publication
 * @param sourceUrl        optional reference link to the original source
 */
public record PostDraft (
        Long authorTelegramId,
        PostCategory category,
        String title,
        String content,
        String sourceUrl
) {
    /**
     * Creates an empty {@link PostDraft} initialized only with the author's Telegram ID.
     *
     * @param authorTelegramId unique Telegram identifier of the author
     * @return a new empty {@link PostDraft}
     */
    public static PostDraft empty(Long authorTelegramId) {
        return new PostDraft(authorTelegramId, null, null, null, null);
    }

    /**
     * Checks whether all required fields ({@code category}, {@code title}, and {@code content}) are populated.
     *
     * @return {@code true} if the draft is ready for submission, {@code false} otherwise
     */
    public boolean isComplete() {
        return category != null
                && title != null && !title.isBlank()
                && content != null && !content.isBlank();
    }

    /**
     * Creates a copy of this draft with an updated category.
     *
     * @param newCategory topic category to assign
     * @return new {@link PostDraft} instance with the specified category
     */
    public PostDraft withCategory (PostCategory newCategory) {
        return new PostDraft(authorTelegramId(), newCategory, title(), content(), sourceUrl());
    }

    /**
     * Creates a copy of this draft with an updated title.
     *
     * @param newTitle publication headline to assign
     * @return new {@link PostDraft} instance with the specified title
     */
    public PostDraft withTitle (String newTitle) {
        return new PostDraft(authorTelegramId(), category(), newTitle, content(), sourceUrl());
    }

    /**
     * Creates a copy of this draft with updated content text.
     *
     * @param newContent publication body content to assign
     * @return new {@link PostDraft} instance with the specified content
     */
    public PostDraft withContent (String newContent) {
        return new PostDraft(authorTelegramId(), category(), title(), newContent, sourceUrl());
    }

    /**
     * Creates a copy of this draft with an updated source URL.
     *
     * @param newSourceUrl reference URL to assign
     * @return new {@link PostDraft} instance with the specified source link
     */
    public PostDraft withSourceUrl (String newSourceUrl) {
        return new PostDraft(authorTelegramId(), category(), title(), content(), newSourceUrl);
    }
}
