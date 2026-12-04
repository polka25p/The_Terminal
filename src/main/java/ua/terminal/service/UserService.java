package ua.terminal.service;

import ua.terminal.config.AppConfig;
import ua.terminal.dao.UserDao;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.Role;

import java.time.Instant;
import java.util.Optional;

public class UserService {
    private final UserDao userDao;

    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    public UserRecord registerOrUpdate(Long telegramId, String username) {
        Optional<UserRecord> existingUser = userDao.findByTelegramId(telegramId);

        Role role = existingUser
                .map(UserRecord::role)
                .orElseGet(() -> isConfiguredAdmin(telegramId) ? Role.ADMIN : Role.USER);

        UserRecord userToSave = new UserRecord(
                existingUser.map(UserRecord::id).orElse(null),
                telegramId,
                username,
                role,
                existingUser.map(UserRecord::createdAt).orElse(Instant.now())
        );

        return userDao.save(userToSave);
    }

    public Optional<UserRecord> findByTelegramId(Long telegramId) {
        return userDao.findByTelegramId(telegramId);
    }

    public boolean isAdmin(Long telegramId) {
        if (isConfiguredAdmin(telegramId)) {
            return true;
        }
        return userDao.findByTelegramId(telegramId)
                .map(user -> user.role() == Role.ADMIN)
                .orElse(false);
    }

    private boolean isConfiguredAdmin(Long telegramId) {
        Long adminId = AppConfig.getAdminTelegramId();
        return adminId != null && adminId != 0L && adminId.equals(telegramId);
    }
}
