package ua.terminal.dao.jdbc;

import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;

import java.util.Optional;

public class UserDaoJdbc implements UserDao {
    @Override
    public UserRecord save(UserRecord user) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public Optional<UserRecord> findByTelegramId(Long telegramId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
