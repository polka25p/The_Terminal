package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.PostDao;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostCategory;
import ua.terminal.model.enums.PostStatus;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link PostDao} for managing post persistence in PostgreSQL.
 */
public class PostDaoJdbc implements PostDao {
    private static final String POST_COLUMNS =
            "id, author_id, category, title, content, source_url, status, rejection_reason, telegram_message_id, created_at, published_at";

    private static final String INSERT_SQL =
            "INSERT INTO posts (author_id, category, title, content, source_url, status, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING " + POST_COLUMNS;

    private static final String FIND_BY_ID_SQL =
            "SELECT " + POST_COLUMNS + " FROM posts WHERE id = ?";

    private static final String FIND_BY_STATUS_SQL =
            "SELECT " + POST_COLUMNS + " FROM posts WHERE status = ? ORDER BY created_at ASC";

    private static final String FIND_BY_AUTHOR_SQL =
            "SELECT " + POST_COLUMNS + " FROM posts WHERE author_id = ? ORDER BY created_at DESC LIMIT ? OFFSET ?";

    private static final String COUNT_BY_AUTHOR_SQL =
            "SELECT COUNT(*) FROM posts WHERE author_id = ?";

    private static final String LOCK_FOR_PUBLISHING_SQL =
            "UPDATE posts SET status = 'PUBLISHING' WHERE id = ? AND status = 'PENDING'";

    private static final String APPROVE_POST_SQL = """
            UPDATE posts
            SET status = ?, telegram_message_id = ?, published_at = ?
            WHERE id = ? AND status IN (?, ?)
            """;

    private static final String REJECT_SQL = """
            UPDATE posts
            SET status = 'REJECTED', rejection_reason = ?
            WHERE id = ? AND status = 'PENDING'
            """;

    private static final String UPDATE_STATUS_SQL = """
            UPDATE posts
            SET status = ?
            WHERE id = ?
            """;

    private final DataSource dataSource;

    /**
     * Creates a {@code PostDaoJdbc} backed by the default {@link DataSource} from {@link DatabaseConfig}.
     */
    public PostDaoJdbc() {
        this(DatabaseConfig.getDataSource());
    }

    /**
     * Creates a {@code PostDaoJdbc} using the provided {@link DataSource}.
     *
     * @param dataSource the JDBC {@link DataSource} used to acquire database connections
     */
    public PostDaoJdbc(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Inserts a new post into the {@code posts} table and returns the persisted record.
     *
     * @param post the post entity to persist; defaults {@code createdAt} to current time and {@code status} to {@link PostStatus#PENDING} if {@code null}
     * @return the persisted {@link PostRecord} with database-assigned fields
     * @throws IllegalStateException if the database fails to return the persisted row
     * @throws RuntimeException      if a database access error occurs
     */
    @Override
    public PostRecord save(PostRecord post) {
        Instant createdAt = post.createdAt() != null ? post.createdAt() : Instant.now();
        PostStatus status = post.status() != null ? post.status() : PostStatus.PENDING;

        try (Connection conn = dataSource.getConnection();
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

    /**
     * Queries the {@code posts} table for a record matching the specified post ID.
     *
     * @param id the unique post identifier
     * @return an {@link Optional} containing the mapped {@link PostRecord}, or empty if not found
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public Optional<PostRecord> findById(Long id) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_ID_SQL)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error finding post by id=" + id, e);
        }
    }

    /**
     * Queries the {@code posts} table for all records matching the given status, ordered by {@code created_at} ascending.
     *
     * @param status the {@link PostStatus} to filter posts by
     * @return a list of mapped {@link PostRecord} entries, or an empty list if none match
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public List<PostRecord> findByStatus(PostStatus status) {
        List<PostRecord> posts = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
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

    /**
     * Queries a paginated page of posts authored by the given user, ordered by {@code created_at} descending.
     *
     * @param authorId internal database ID of the author
     * @param limit    maximum number of rows to fetch
     * @param offset   number of leading rows to skip
     * @return a list of mapped {@link PostRecord} entries, or an empty list if none match
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public List<PostRecord> findByAuthorId(Long authorId, int limit, int offset) {
        List<PostRecord> posts = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_AUTHOR_SQL)) {

            stmt.setLong(1, authorId);
            stmt.setInt(2, limit);
            stmt.setInt(3, offset);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    posts.add(mapRow(rs));
                }
            }
            return posts;
        } catch (SQLException e) {
            throw new RuntimeException("Error finding posts by authorId=" + authorId, e);
        }
    }

    /**
     * Counts all rows in the {@code posts} table belonging to the specified author.
     *
     * @param authorId internal database ID of the author
     * @return total number of posts for the author, or {@code 0} if none exist
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public int countByAuthorId(Long authorId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(COUNT_BY_AUTHOR_SQL)) {

            stmt.setLong(1, authorId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting posts for authorId=" + authorId, e);
        }
    }

    /**
     * Atomically updates a post's status from {@link PostStatus#PENDING} to {@link PostStatus#PUBLISHING}
     * to guard against concurrent publication of the same post.
     *
     * @param postId the unique identifier of the post to lock
     * @return {@code true} if exactly one pending post was transitioned to {@link PostStatus#PUBLISHING}, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean tryLockForPublishing(Long postId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(LOCK_FOR_PUBLISHING_SQL)) {

            stmt.setLong(1, postId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error locking post id=" + postId, e);
        }
    }

    /**
     * Approves a {@link PostStatus#PENDING} or {@link PostStatus#PUBLISHING} post within an explicit database
     * transaction, setting its status to {@link PostStatus#APPROVED}, storing the Telegram message ID,
     * and recording the current timestamp as {@code published_at}.
     * Rolls back the transaction if no matching row is updated or if an error occurs.
     *
     * @param postId            the unique identifier of the post to approve
     * @param telegramMessageId the Telegram message identifier assigned upon publication
     * @return {@code true} if exactly one pending or publishing post was updated and committed, {@code false} otherwise
     * @throws RuntimeException if a database or transaction error occurs
     */
    @Override
    public boolean approveAndPublish(Long postId, Long telegramMessageId) {
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement stmt = conn.prepareStatement(APPROVE_POST_SQL)) {
                stmt.setString(1, PostStatus.APPROVED.name());
                stmt.setLong(2, telegramMessageId);
                stmt.setTimestamp(3, Timestamp.from(Instant.now()));
                stmt.setLong(4, postId);
                stmt.setString(5, PostStatus.PENDING.name());
                stmt.setString(6, PostStatus.PUBLISHING.name());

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

    /**
     * Marks a {@link PostStatus#PENDING} post as {@link PostStatus#REJECTED} and stores the provided rejection reason.
     *
     * @param postId          the unique identifier of the post to reject
     * @param rejectionReason explanation for rejecting the post
     * @return {@code true} if exactly one pending post was updated, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean rejectPost(Long postId, String rejectionReason) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(REJECT_SQL)) {

            stmt.setString(1, rejectionReason);
            stmt.setLong(2, postId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error rejecting post id=" + postId, e);
        }
    }

    /**
     * Updates the {@code status} column of the specified post in the {@code posts} table.
     *
     * @param postId    the unique identifier of the post to update
     * @param newStatus the new {@link PostStatus} to set
     * @return {@code true} if exactly one post record was updated, {@code false} otherwise
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public boolean updateStatus(Long postId, PostStatus newStatus) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UPDATE_STATUS_SQL)) {

            stmt.setString(1, newStatus.name());
            stmt.setLong(2, postId);
            return stmt.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("Error updating status for post id=" + postId, e);
        }
    }

    /**
     * Queries posts whose {@code created_at} timestamp falls within the optional {@code [from, to)} bounds,
     * ordered by {@code created_at} descending.
     *
     * @param from inclusive start timestamp, or {@code null} for no lower bound
     * @param to   exclusive end timestamp, or {@code null} for no upper bound
     * @return a list of mapped {@link PostRecord} entries matching the period
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public List<PostRecord> findByPeriod(Instant from, Instant to) {
        StringBuilder sql = new StringBuilder("SELECT ").append(POST_COLUMNS).append(" FROM posts WHERE 1=1");
        if (from != null) {
            sql.append(" AND created_at >= ?");
        }
        if (to != null) {
            sql.append(" AND created_at < ?");
        }
        sql.append(" ORDER BY created_at DESC");

        List<PostRecord> posts = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            if (from != null) {
                stmt.setTimestamp(idx++, Timestamp.from(from));
            }
            if (to != null) {
                stmt.setTimestamp(idx, Timestamp.from(to));
            }

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    posts.add(mapRow(rs));
                }
            }
            return posts;
        } catch (SQLException e) {
            throw new RuntimeException("Error querying posts by period", e);
        }
    }

    /**
     * Maps the current row of a {@link ResultSet} into a {@link PostRecord}.
     *
     * @param rs the active result set positioned at a valid post row
     * @return the constructed {@link PostRecord}
     * @throws SQLException if a column access error occurs
     */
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
                rs.getString("rejection_reason"),
                telegramMessageId,
                createdAtTs != null ? createdAtTs.toInstant() : null,
                publishedAtTs != null ? publishedAtTs.toInstant() : null
        );
    }
}
