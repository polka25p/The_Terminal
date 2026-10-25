package ua.terminal.model.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.enums.PostCategory;

import static org.junit.jupiter.api.Assertions.*;

class PostDraftTest {

    @Test
    @DisplayName("Should create draft and immutably update fields using wither methods")
    void shouldUpdateFieldsImmutably() {
        PostDraft initial = new PostDraft(12345L, null, null, null, null);

        PostDraft withCategory = initial.withCategory(PostCategory.RELEASE);
        PostDraft withTitle = withCategory.withTitle("Java 21 Release");
        PostDraft withContent = withTitle.withContent("Virtual threads and records are awesome");
        PostDraft fullDraft = withContent.withSourceUrl("https://openjdk.org");

        assertNull(initial.category());
        assertNull(initial.title());

        assertEquals(12345L, fullDraft.authorTelegramId());
        assertEquals(PostCategory.RELEASE, fullDraft.category());
        assertEquals("Java 21 Release", fullDraft.title());
        assertEquals("Virtual threads and records are awesome", fullDraft.content());
        assertEquals("https://openjdk.org", fullDraft.sourceUrl());

        assertNotSame(initial, fullDraft);
    }
}