package ua.terminal.model.dto;

import ua.terminal.model.enums.PostCategory;

public record PostDraft (
        Long authorTelegramId,
        PostCategory category,
        String title,
        String content,
        String sourceUrl
) {
    public PostDraft withCategory (PostCategory newCategory) {
        return new PostDraft(authorTelegramId(), newCategory, title(), content(), sourceUrl());
    }

    public PostDraft withTitle (String newTitle) {
        return new PostDraft(authorTelegramId(), category(), newTitle, content(), sourceUrl());
    }

    public PostDraft withContent (String newContent) {
        return new PostDraft(authorTelegramId(), category(), title(), newContent, sourceUrl());
    }

    public PostDraft withSourceUrl (String newSourceUrl) {
        return new PostDraft(authorTelegramId(), category(), title(), content(), newSourceUrl);
    }
}
