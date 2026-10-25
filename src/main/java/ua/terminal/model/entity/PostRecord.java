package ua.terminal.model.entity;

import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;

/**
 * Immutable database entity representation of a publication.
 *
 * @param id                unique database primary key
 * @param authorId          foreign key referencing the authoring user in the database
 * @param category          content category (RELEASE, NEWS, DISCUSS, TIL)
 * @param title             headline of the publication
 * @param content           main markdown-formatted text content
 * @param sourceUrl         optional reference link to original source
 * @param status            current moderation lifecycle status
 * @param telegramMessageId published message ID in the public channel (null if pending/rejected)
 * @param createdAt         submission timestamp
 * @param publishedAt       channel publication timestamp (null if not yet approved)
 */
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
