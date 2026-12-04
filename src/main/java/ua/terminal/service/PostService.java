package ua.terminal.service;

import ua.terminal.dao.PostDao;
import ua.terminal.dao.UserDao;
import ua.terminal.model.dto.PostDraft;
import ua.terminal.model.entity.PostRecord;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.PostStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class PostService {
    private final PostDao postDao;
    private final UserDao userDao;

    public PostService(PostDao postDao, UserDao userDao) {
        this.postDao = postDao;
        this.userDao = userDao;
    }

    public PostRecord submitDraft(PostDraft draft) {
        UserRecord author = userDao.findByTelegramId(draft.authorTelegramId())
                .orElseThrow(() -> new IllegalStateException(
                        "Author not found in database for telegramId=" + draft.authorTelegramId()
                ));

        PostRecord newPost = new PostRecord(
                null,
                author.id(),
                draft.category(),
                draft.title(),
                draft.content(),
                draft.sourceUrl(),
                PostStatus.PENDING,
                null,
                Instant.now(),
                null
        );

        return postDao.save(newPost);
    }

    public Optional<PostRecord> getPostById(Long postId) {
        return postDao.findById(postId);
    }

    public List<PostRecord> getPendingPosts() {
        return postDao.findByStatus(PostStatus.PENDING);
    }
}
