package ua.terminal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import ua.terminal.bot.handler.AdminCallbackHandler;
import ua.terminal.bot.handler.UserCommandHandler;
import ua.terminal.service.UserService;

public class UpdateRouter {
    private static final Logger log = LoggerFactory.getLogger(UpdateRouter.class);

    private final UserService userService;
    private final UserCommandHandler userCommandHandler;
    private final AdminCallbackHandler adminCallbackHandler;

    public UpdateRouter(UserService userService,
                        UserCommandHandler userCommandHandler,
                        AdminCallbackHandler adminCallbackHandler) {
        this.userService = userService;
        this.userCommandHandler = userCommandHandler;
        this.adminCallbackHandler = adminCallbackHandler;
    }

    public void route(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                CallbackQuery callback = update.getCallbackQuery();
                Long userId = callback.getFrom().getId();
                String data = callback.getData();

                if (data != null && (data.startsWith("approve_") || data.startsWith("reject_"))) {
                    if (userService.isAdmin(userId)) {
                        adminCallbackHandler.handleCallback(callback);
                    } else {
                        log.warn("Unauthorized moderation attempt by userId={}", userId);
                    }
                } else {
                    userCommandHandler.handleCallback(callback);
                }
                return;
            }

            if (update.hasMessage() && update.getMessage().hasText()) {
                Message message = update.getMessage();
                userCommandHandler.handleMessage(message);
            }
        } catch (Exception e) {
            log.error("Unhandled exception while routing update", e);
        }
    }
}
