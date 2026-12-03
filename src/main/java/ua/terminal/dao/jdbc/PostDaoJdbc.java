package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.PostDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;

import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PostDaoJdbc implements PostDao {
    private static final String INSERT_SQL = """
            INSERT INTO posts (author_id, category, title, content, source_url, status, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            RETURNING id, author_id, category, title, content, source_url, status, telegram_message_id, created_at, published_at
            """;

    private static final String FIND_BY_ID_SQL = """
            SELECT id, author_id, category, title, content, source_url, status, telegram_message_id, created_at, published_at
            FROM posts
            WHERE id = ?
            """;

    private static final String FIND_BY_STATUS_SQL = """
            SELECT id, author_id, category, title, content, source_url, status, telegram_message_id, created_at, published_at
            FROM posts
            WHERE status = ?
            ORDER BY created_at ASC
            """;

    private static final String APPROVE_POST_SQL = """
            UPDATE posts
            SET status = ?, telegram_message_id = ?, published_at = ?
            WHERE id = ? AND status = ?
            """;

    private static final String UPDATE_STATUS_SQL = """
            UPDATE posts
            SET status = ?
            WHERE id = ?
            """;

    @Override
    public PostRecord save(PostRecord post) {
        Instant createdAt = post.createdAt() != null ? post.createdAt() : Instant.now();
        PostStatus status = post.status() != null ? post.status() : PostStatus.PENDING;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(INSERT_SQL)) {

            stmt.setLong(1, post.authorId());
            stmt.setString(2, post.category().name());
            stmt.setString(3, post.title());
            stmt.setString(4, post.content());
            stmt.setString(5, post.sourceUrl());
            stmt.setString(6, status.name());
            stmt.setTimestamp(7, Timestamp.from(createdAt));

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                throw new IllegalStateException("Failed to save post: no row returned");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error saving post titled '" + post.title() + "'", e);
        }
    }

    @Override
    public Optional<PostRecord> findById(Long id) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_ID_SQL)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding post by id=" + id, e);
        }
    }

    @Override
    public List<PostRecord> findByStatus(PostStatus status) {
        List<PostRecord> posts = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_STATUS_SQL)) {

            stmt.setString(1, status.name());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    posts.add(mapRow(rs));
                }
            }
            return posts;
        } catch (SQLException e) {
            throw new RuntimeException("Error finding posts by status=" + status, e);
        }
    }

    @Override
    public boolean approveAndPublish(Long postId, Long telegramMessageId) {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement stmt = conn.prepareStatement(APPROVE_POST_SQL)) {
                stmt.setString(1, PostStatus.APPROVED.name());
                stmt.setLong(2, telegramMessageId);
                stmt.setTimestamp(3, Timestamp.from(Instant.now()));
                stmt.setLong(4, postId);
                stmt.setString(5, PostStatus.PENDING.name());

                int updatedRows = stmt.executeUpdate();
                if (updatedRows == 1) {
                    conn.commit();
                    return true;
                } else {
                    conn.rollback();
                    return false;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Transaction error while approving post id=" + postId, e);
        }
    }

    @Override
    public boolean updateStatus(Long postId, PostStatus newStatus) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UPDATE_STATUS_SQL)) {

            stmt.setString(1, newStatus.name());
            stmt.setLong(2, postId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error updating status for post id=" + postId, e);
        }
    }

    private PostRecord mapRow(ResultSet rs) throws SQLException {
        Timestamp createdAtTs = rs.getTimestamp("created_at");
        Timestamp publishedAtTs = rs.getTimestamp("published_at");
        long msgId = rs.getLong("telegram_message_id");
        Long telegramMessageId = rs.wasNull() ? null : msgId;

        return new PostRecord(
                rs.getLong("id"),
                rs.getLong("author_id"),
                PostCategory.valueOf(rs.getString("category")),
                rs.getString("title"),
                rs.getString("content"),
                rs.getString("source_url"),
                PostStatus.valueOf(rs.getString("status")),
                telegramMessageId,
                createdAtTs != null ? createdAtTs.toInstant() : null,
                publishedAtTs != null ? publishedAtTs.toInstant() : null
        );
    }
}
