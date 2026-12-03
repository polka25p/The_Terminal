package ua.terminal.dao;

import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.enums.PostStatus;

import java.util.List;
import java.util.Optional;

public interface PostDao {
    PostRecord save(PostRecord post);
    Optional<PostRecord> findById(Long id);
    List<PostRecord> findByStatus(PostStatus status);
    boolean approveAndPublish(Long postId, Long telegramMessageId);
    boolean updateStatus(Long postId, PostStatus newStatus);
}
