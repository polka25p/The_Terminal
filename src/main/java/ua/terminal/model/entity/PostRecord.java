package ua.terminal.model.entity;

import ua.terminal.model.dto.PostDraft;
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
 * @param content           main text content of the publication
 * @param sourceUrl         optional reference link to original source
 * @param status            current moderation lifecycle status
 * @param rejectionReason   optional reason explaining why the post was rejected (null unless rejected)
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
        String rejectionReason,
        Long telegramMessageId,
        Instant createdAt,
        Instant publishedAt
) {
    /**
     * Creates a new unsaved {@link PostRecord} in {@link PostStatus#PENDING} status from a user's {@link PostDraft}.
     *
     * @param authorId  internal database ID of the authoring user
     * @param draft     the completed post draft
     * @param createdAt submission timestamp
     * @return a new pending {@link PostRecord} ready for persistence
     */
    public static PostRecord newPending(Long authorId, PostDraft draft, Instant createdAt) {
        return new PostRecord(
                null,
                authorId,
                draft.category(),
                draft.title(),
                draft.content(),
                draft.sourceUrl(),
                PostStatus.PENDING,
                null,
                null,
                createdAt,
                null
        );
    }
}
