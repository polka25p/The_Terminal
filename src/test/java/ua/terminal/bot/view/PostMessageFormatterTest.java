package ua.terminal.bot.view;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;
import ua.terminal.model.enums.Role;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PostMessageFormatterTest {

    @Test
    @DisplayName("Should escape HTML special characters safely and return empty string for null")
    void shouldEscapeHtmlCharacters() {
        assertEquals("", HtmlEscaper.escape(null));
        assertEquals("&lt;b&gt;A &amp; &quot;B&quot;&lt;/b&gt;", HtmlEscaper.escape("<b>A & \"B\"</b>"));
    }

    @Test
    @DisplayName("Should format draft preview with escaped content and optional source URL")
    void shouldFormatDraftPreview() {
        PostDraft draft = PostDraft.empty(1L)
                .withCategory(PostCategory.RELEASE)
                .withTitle("Java <21> & Beyond")
                .withContent("Use \"records\" safely.")
                .withSourceUrl("https://example.com/?a=1&b=2");

        String preview = PostMessageFormatter.formatDraftPreview(draft, "Dev <Pro>");

        assertTrue(preview.contains("[PREVIEW // RELEASE]"));
        assertTrue(preview.contains("<b>Java &lt;21&gt; &amp; Beyond</b>"));
        assertTrue(preview.contains("Use &quot;records&quot; safely."));
        assertTrue(preview.contains("href=\"https://example.com/?a=1&amp;b=2\""));
        assertTrue(preview.contains("<code>Dev &lt;Pro&gt;</code>"));

        String previewWithoutUrl = PostMessageFormatter.formatDraftPreview(draft.withSourceUrl(null), "Anonymous");
        assertFalse(previewWithoutUrl.contains("Першоджерело"));
    }

    @Test
    @DisplayName("Should format channel post with category tag, author signature, and lowercase hashtag")
    void shouldFormatChannelPost() {
        PostRecord post = new PostRecord(
                10L, 1L, PostCategory.TIL, "JDBC Tip", "Always close streams.",
                "https://docs.oracle.com", PostStatus.APPROVED, null, 77L, Instant.now(), Instant.now()
        );

        String formatted = PostMessageFormatter.formatChannelPost(post, "@dev");

        assertTrue(formatted.contains("<code>[TIL]</code> <b>JDBC Tip</b>"));
        assertTrue(formatted.contains("Always close streams."));
        assertTrue(formatted.contains("href=\"https://docs.oracle.com\""));
        assertTrue(formatted.contains("<i>@dev</i>"));
        assertTrue(formatted.endsWith("#til"));
    }

    @Test
    @DisplayName("Should format moderation card showing real author identity and channel alias")
    void shouldFormatModerationCard() {
        UserRecord author = new UserRecord(1L, 555L, "real_user", "Public Alias", Role.USER, null, null, Instant.now());
        PostRecord post = new PostRecord(
                42L, 1L, PostCategory.NEWS, "Breaking", "Details", null,
                PostStatus.PENDING, null, null, Instant.now(), null
        );

        String card = PostMessageFormatter.formatModerationCard(post, author);

        assertTrue(card.contains("[MODERATION QUEUE // #42]"));
        assertTrue(card.contains("@real_user"));
        assertTrue(card.contains("<code>555</code>"));
        assertTrue(card.contains("<code>Public Alias</code>"));
    }

    @Test
    @DisplayName("Should format empty and populated user posts pages with deep-links and rejection reasons")
    void shouldFormatUserPostsPage() {
        String empty = PostMessageFormatter.formatUserPostsPage(List.of(), 0, 1, 0, "@the_terminal_feed");
        assertTrue(empty.contains("У вас ще немає поданих постів"));

        Instant createdAt = Instant.parse("2026-05-01T10:00:00Z");
        PostRecord approved = new PostRecord(
                1L, 1L, PostCategory.RELEASE, "Approved Post", "Body", null,
                PostStatus.APPROVED, null, 900L, createdAt, createdAt
        );
        PostRecord rejected = new PostRecord(
                2L, 1L, PostCategory.NEWS, "Rejected Post", "Body", null,
                PostStatus.REJECTED, "Не відповідає тематиці", null, createdAt, null
        );

        String page = PostMessageFormatter.formatUserPostsPage(List.of(approved, rejected), 0, 2, 7, "@the_terminal_feed");

        assertTrue(page.contains("всього: 7 | стор. 1/2"));
        assertTrue(page.contains("https://t.me/the_terminal_feed/900"));
        assertTrue(page.contains("Не відповідає тематиці"));
    }
}
