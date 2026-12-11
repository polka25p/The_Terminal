package ua.terminal.model.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.enums.PostCategory;

import static org.junit.jupiter.api.Assertions.*;

class PostDraftTest {

    @Test
    @DisplayName("Should create draft and immutably update fields using wither methods")
    void shouldUpdateFieldsImmutably() {
        PostDraft initial = PostDraft.empty(12345L);

        PostDraft withCategory = initial.withCategory(PostCategory.RELEASE);
        PostDraft withTitle = withCategory.withTitle("Java 21 Release");
        PostDraft withContent = withTitle.withContent("Virtual threads and records are awesome");
        PostDraft fullDraft = withContent.withSourceUrl("https://openjdk.org");

        assertNull(initial.category());
        assertNull(initial.title());
        assertFalse(initial.isComplete());

        assertEquals(12345L, fullDraft.authorTelegramId());
        assertEquals(PostCategory.RELEASE, fullDraft.category());
        assertEquals("Java 21 Release", fullDraft.title());
        assertEquals("Virtual threads and records are awesome", fullDraft.content());
        assertEquals("https://openjdk.org", fullDraft.sourceUrl());
        assertTrue(fullDraft.isComplete());

        assertNotSame(initial, fullDraft);
    }

    @Test
    @DisplayName("Should consider draft complete without optional sourceUrl and incomplete when required fields are blank")
    void shouldValidateDraftCompleteness() {
        PostDraft withoutUrl = PostDraft.empty(1L)
                .withCategory(PostCategory.TIL)
                .withTitle("Title")
                .withContent("Body");

        assertTrue(withoutUrl.isComplete());
        assertFalse(withoutUrl.withCategory(null).isComplete());
        assertFalse(withoutUrl.withTitle("   ").isComplete());
        assertFalse(withoutUrl.withContent("").isComplete());
    }
}
