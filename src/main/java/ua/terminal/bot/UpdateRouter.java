package ua.terminal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import ua.terminal.bot.fsm.SessionManager;
import ua.terminal.bot.handler.*;
import ua.terminal.bot.view.HtmlEscaper;
import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.dto.CallbackData;
import ua.terminal.model.entity.UserRecord;
import ua.terminal.model.enums.StatsPeriod;
import ua.terminal.model.enums.UserState;
import ua.terminal.service.UserService;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Central dispatcher for incoming Telegram {@link Update} objects.
 * Registers users, enforces ban and administrator RBAC checks, and delegates text messages and
 * typed {@link CallbackData} actions to specialized handlers.
 */
public class UpdateRouter {
    private static final Logger log = LoggerFactory.getLogger(UpdateRouter.class);
    private static final DateTimeFormatter BAN_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Kyiv"));

    private final MessageSender sender;
    private final SessionManager sessionManager;
    private final UserService userService;
    private final UserCommandHandler userCommandHandler;
    private final PostWizardHandler postWizardHandler;
    private final StatsHandler statsHandler;
    private final ReactionCallbackHandler reactionCallbackHandler;
    private final AdminCallbackHandler adminCallbackHandler;

    /**
     * Creates a new {@code UpdateRouter} with all required messaging, session, service, and handler dependencies.
     *
     * @param sender                  outbound Telegram {@link MessageSender}
     * @param sessionManager          in-memory FSM state manager
     * @param userService             service managing user registration, bans, and admin checks
     * @param userCommandHandler      handler for onboarding, nickname changes, and personal post history
     * @param postWizardHandler       handler for the multi-step post creation wizard
     * @param statsHandler            handler for personal and admin statistics
     * @param reactionCallbackHandler handler for channel post reaction toggles
     * @param adminCallbackHandler    handler for moderation queue and admin actions
     */
    public UpdateRouter(MessageSender sender,
                        SessionManager sessionManager,
                        UserService userService,
                        UserCommandHandler userCommandHandler,
                        PostWizardHandler postWizardHandler,
                        StatsHandler statsHandler,
                        ReactionCallbackHandler reactionCallbackHandler,
                        AdminCallbackHandler adminCallbackHandler) {
        this.sender = sender;
        this.sessionManager = sessionManager;
        this.userService = userService;
        this.userCommandHandler = userCommandHandler;
        this.postWizardHandler = postWizardHandler;
        this.statsHandler = statsHandler;
        this.reactionCallbackHandler = reactionCallbackHandler;
        this.adminCallbackHandler = adminCallbackHandler;
    }

    /**
     * Routes an incoming Telegram {@link Update} to either callback or text message handling,
     * catching and logging any unexpected runtime exceptions.
     *
     * @param update the incoming Telegram update to process
     */
    public void route(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                routeCallback(update.getCallbackQuery());
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                routeTextMessage(update.getMessage());
            }
        } catch (Exception e) {
            log.error("Unhandled error while routing Telegram update", e);
        }
    }

    private void routeTextMessage(Message message) {
        Long telegramId = message.getFrom().getId();
        String username = message.getFrom().getUserName();
        String text = message.getText().trim();

        UserRecord user = userService.registerOrUpdate(telegramId, username);

        if (isBlockedByBan(user)) {
            return;
        }

        if ("/start".equals(text)) {
            userCommandHandler.handleStart(user);
            return;
        }
        if ("/cancel".equals(text)) {
            sessionManager.resetSession(telegramId);
            sender.sendHtmlMessage(telegramId, "❌ Поточну дію скасовано.", KeyboardFactory.mainMenu(userService.isAdmin(telegramId)));
            return;
        }

        switch (text) {
            case KeyboardFactory.BTN_NEW_POST, "/new_post" -> {
                postWizardHandler.startWizard(telegramId);
                return;
            }
            case KeyboardFactory.BTN_MY_POSTS, "/my_posts" -> {
                userCommandHandler.showMyPosts(telegramId, 0);
                return;
            }
            case KeyboardFactory.BTN_USER_STATS, "/stats" -> {
                statsHandler.showUserStats(telegramId, StatsPeriod.THIS_WEEK);
                return;
            }
            case KeyboardFactory.BTN_CHANGE_NICK -> {
                userCommandHandler.promptChangeNickname(user);
                return;
            }
            case KeyboardFactory.BTN_ADMIN_QUEUE, "/pending" -> {
                if (userService.isAdmin(telegramId)) {
                    adminCallbackHandler.showPendingQueue(telegramId);
                }
                return;
            }
            case KeyboardFactory.BTN_ADMIN_STATS -> {
                if (userService.isAdmin(telegramId)) {
                    statsHandler.showAdminStats(telegramId, StatsPeriod.THIS_WEEK);
                }
                return;
            }

            case KeyboardFactory.BTN_ADMIN_BANNED -> {
                if (userService.isAdmin(telegramId)) {
                    adminCallbackHandler.showBannedUsers(telegramId);
                }
                return;
            }

            default -> {
            }
        }

        UserState state = sessionManager.getState(telegramId);
        if (state == UserState.AWAITING_DISPLAY_NAME) {
            userCommandHandler.handleNicknameTextInput(user, text);
        } else if (state != UserState.IDLE) {
            postWizardHandler.handleTextStep(user, text);
        } else {
            sender.sendHtmlMessage(telegramId, "ℹ️ Оберіть дію з меню нижче:", KeyboardFactory.mainMenu(userService.isAdmin(telegramId)));
        }
    }

    private void routeCallback(CallbackQuery callback) {
        CallbackContext ctx = CallbackContext.from(callback);
        var parsedOpt = CallbackData.parse(callback.getData());

        if (parsedOpt.isEmpty()) {
            sender.answerCallback(ctx.callbackId(), "Невідома дія", false);
            return;
        }

        CallbackData data = parsedOpt.get();

        if (data.action().isAdminOnly() && !userService.isAdmin(ctx.userId())) {
            sender.answerCallback(ctx.callbackId(), "⛔ Доступ заборонено", true);
            return;
        }

        UserRecord user = userService.registerOrUpdate(ctx.userId(), callback.getFrom().getUserName());

        if (data.action() != CallbackData.Action.REACT_POST && isBlockedByBan(user)) {
            sender.answerCallback(ctx.callbackId(), "⛔ Ваш акаунт тимчасово заблоковано", true);
            return;
        }

        switch (data.action()) {
            case NICKNAME_USE_USERNAME -> userCommandHandler.handleNicknameUseUsername(ctx, user);
            case NICKNAME_ANONYMOUS -> userCommandHandler.handleNicknameAnonymous(ctx, user);
            case NICKNAME_CANCEL -> userCommandHandler.handleNicknameCancel(ctx, user);

            case SELECT_CATEGORY -> postWizardHandler.handleCategorySelected(ctx, data.argument());
            case SKIP_URL -> postWizardHandler.handleSkipUrl(ctx, user);
            case BACK_STEP -> postWizardHandler.handleBackStep(ctx, user);
            case CONFIRM_POST -> postWizardHandler.handleConfirmPost(ctx, user);
            case CANCEL_POST -> postWizardHandler.handleCancelPost(ctx);

            case MY_POSTS_PAGE -> userCommandHandler.handleMyPostsPageCallback(ctx, data.targetId().intValue());

            case USER_STATS_PERIOD -> statsHandler.handleUserStatsCallback(ctx, data.argument());
            case ADMIN_STATS_PERIOD -> statsHandler.handleAdminStatsCallback(ctx, data.argument());

            case REACT_POST -> reactionCallbackHandler.handleReaction(ctx, data.targetId(), data.argument());

            case APPROVE_POST -> adminCallbackHandler.handleApprove(ctx, data.targetId());
            case REJECT_MENU -> adminCallbackHandler.handleRejectMenu(ctx, data.targetId());
            case REJECT_BACK -> adminCallbackHandler.handleRejectBack(ctx, data.targetId());
            case REJECT_CONFIRM -> adminCallbackHandler.handleRejectConfirm(ctx, data.targetId(), data.argument());
            case BAN_USER_24H -> adminCallbackHandler.handleBan24h(ctx, data.targetId());
            case CLOSE_VIEW -> {
                sender.answerCallback(ctx.callbackId(), "", false);
                sender.editHtmlMessage(ctx.chatId(), ctx.messageId(), "📟 Повернулись у головне меню. Оберіть дію на панелі знизу.", null);
            }
            case UNBAN_USER -> adminCallbackHandler.handleUnban(ctx, data.targetId());
        }
    }

    private boolean isBlockedByBan(UserRecord user) {
        if (userService.isAdmin(user.telegramId()) || !user.isBanned(Instant.now())) {
            return false;
        }
        String until = BAN_FMT.format(user.bannedUntil());
        String reason = user.banReason() != null ? user.banReason() : "Порушення правил";
        sender.sendHtmlMessage(
                user.telegramId(),
                "⛔ <b>Доступ до бота тимчасово обмежено до " + until + ".</b>\nПричина: <i>" + HtmlEscaper.escape(reason) + "</i>"
        );
        return true;
    }
}
