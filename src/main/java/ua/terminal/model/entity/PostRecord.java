package ua.terminal.model.entity;

import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;

public record PostRecord (
        Long id,
        Long authorId,
        PostCategory category,
        String title,
        String content,
        String sourceUrl,
        PostStatus status,
        Long telegramMessageId,
        Instant createdAt,
        Instant publishedAt
) {}
