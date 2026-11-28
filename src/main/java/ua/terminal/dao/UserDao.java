package ua.terminal.dao;

import ua.terminal.model.entity.UserRecord;

import java.util.Optional;

public interface UserDao {
    UserRecord save(UserRecord user);
    Optional<UserRecord> findByTelegramId(Long telegramId);
}
