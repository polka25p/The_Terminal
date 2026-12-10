package ua.terminal.dao.jdbc;

import ua.terminal.config.DatabaseConfig;
import ua.terminal.dao.ReactionDao;
import ua.terminal.model.enums.ReactionType;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;

/**
 * JDBC implementation of {@link ReactionDao} for persisting and aggregating post reactions in PostgreSQL.
 */
public class ReactionDaoJdbc implements ReactionDao {
    private static final String SELECT_EXISTING_SQL =
            "SELECT reaction_type FROM post_reactions WHERE post_id = ? AND user_telegram_id = ?";

    private static final String DELETE_REACTION_SQL =
            "DELETE FROM post_reactions WHERE post_id = ? AND user_telegram_id = ?";

    private static final String UPSERT_REACTION_SQL = """
            INSERT INTO post_reactions (post_id, user_telegram_id, reaction_type)
            VALUES (?, ?, ?)
            ON CONFLICT (post_id, user_telegram_id) DO UPDATE
            SET reaction_type = EXCLUDED.reaction_type, created_at = CURRENT_TIMESTAMP
            """;

    private static final String COUNT_BY_POST_SQL =
            "SELECT reaction_type, COUNT(*) AS cnt FROM post_reactions WHERE post_id = ? GROUP BY reaction_type";

    private static final String COUNT_BY_AUTHOR_SQL = """
            SELECT COUNT(r.id)
            FROM post_reactions r
            JOIN posts p ON r.post_id = p.id
            WHERE p.author_id = ?
            """;

    private final DataSource dataSource;

    /**
     * Creates a {@code ReactionDaoJdbc} backed by the default {@link DataSource} from {@link DatabaseConfig}.
     */
    public ReactionDaoJdbc() {
        this(DatabaseConfig.getDataSource());
    }

    /**
     * Creates a {@code ReactionDaoJdbc} using the provided {@link DataSource}.
     *
     * @param dataSource the JDBC {@link DataSource} used to acquire database connections
     */
    public ReactionDaoJdbc(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Toggles a user's reaction in the {@code post_reactions} table by deleting an identical existing reaction
     * or upserting a new/changed {@link ReactionType}.
     *
     * @param postId         the unique ID of the target post
     * @param userTelegramId the reacting user's Telegram ID
     * @param reactionType   the {@link ReactionType} to toggle
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public void toggleReaction(Long postId, Long userTelegramId, ReactionType reactionType) {
        try (Connection conn = dataSource.getConnection()) {
            String existingType = null;
            try (PreparedStatement selectStmt = conn.prepareStatement(SELECT_EXISTING_SQL)) {
                selectStmt.setLong(1, postId);
                selectStmt.setLong(2, userTelegramId);
                try (ResultSet rs = selectStmt.executeQuery()) {
                    if (rs.next()) {
                        existingType = rs.getString("reaction_type");
                    }
                }
            }

            if (reactionType.name().equals(existingType)) {
                try (PreparedStatement deleteStmt = conn.prepareStatement(DELETE_REACTION_SQL)) {
                    deleteStmt.setLong(1, postId);
                    deleteStmt.setLong(2, userTelegramId);
                    deleteStmt.executeUpdate();
                }
            } else {
                try (PreparedStatement upsertStmt = conn.prepareStatement(UPSERT_REACTION_SQL)) {
                    upsertStmt.setLong(1, postId);
                    upsertStmt.setLong(2, userTelegramId);
                    upsertStmt.setString(3, reactionType.name());
                    upsertStmt.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error toggling reaction for postId=" + postId, e);
        }
    }

    /**
     * Aggregates reaction counts per {@link ReactionType} for a post, initializing all enum keys to {@code 0}.
     *
     * @param postId the unique ID of the post
     * @return an {@link EnumMap} mapping each {@link ReactionType} to its count for the post
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public Map<ReactionType, Integer> countByPostId(Long postId) {
        Map<ReactionType, Integer> counts = new EnumMap<>(ReactionType.class);
        for (ReactionType type : ReactionType.values()) {
            counts.put(type, 0);
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(COUNT_BY_POST_SQL)) {

            stmt.setLong(1, postId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ReactionType type = ReactionType.valueOf(rs.getString("reaction_type"));
                    counts.put(type, rs.getInt("cnt"));
                }
            }
            return counts;
        } catch (SQLException e) {
            throw new RuntimeException("Error counting reactions for postId=" + postId, e);
        }
    }

    /**
     * Counts all reactions recorded across every post authored by the specified user.
     *
     * @param authorId internal database ID of the post author
     * @return total number of reactions received by the author's posts, or {@code 0} if none exist
     * @throws RuntimeException if a database access error occurs
     */
    @Override
    public int countTotalByAuthorId(Long authorId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(COUNT_BY_AUTHOR_SQL)) {

            stmt.setLong(1, authorId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error counting total reactions for authorId=" + authorId, e);
        }
    }
}
