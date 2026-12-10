package ua.terminal.bot.handler;

import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.bot.MessageSender;
import ua.terminal.bot.view.PostMessageFormatter;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.enums.StatsPeriod;
import ua.terminal.service.StatsService;

/**
 * Handles displaying and period-switching for personal user statistics and channel-wide admin analytics.
 */
public class StatsHandler {

    private final MessageSender sender;
    private final StatsService statsService;

    /**
     * Creates a new {@code StatsHandler}.
     *
     * @param sender       outbound Telegram {@link MessageSender}
     * @param statsService service aggregating user and admin statistics
     */
    public StatsHandler(MessageSender sender, StatsService statsService) {
        this.sender = sender;
        this.statsService = statsService;
    }

    /**
     * Sends a new message with personal submission and reaction statistics for the specified period.
     *
     * @param telegramId the user's Telegram ID
     * @param period     initial {@link StatsPeriod} to display
     */
    public void showUserStats(Long telegramId, StatsPeriod period) {
        var stats = statsService.getUserStats(telegramId, period);
        sender.sendHtmlMessage(
                telegramId,
                PostMessageFormatter.formatUserStats(stats),
                KeyboardFactory.statsPeriods(false)
        );
    }

    /**
     * Updates an existing personal statistics message when the user selects a different {@link StatsPeriod}.
     *
     * @param ctx       originating callback context
     * @param periodArg enum name of the selected {@link StatsPeriod}
     */
    public void handleUserStatsCallback(CallbackContext ctx, String periodArg) {
        StatsPeriod period = StatsPeriod.valueOf(periodArg);
        var stats = statsService.getUserStats(ctx.userId(), period);
        sender.answerCallback(ctx.callbackId(), period.getLabel(), false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                PostMessageFormatter.formatUserStats(stats),
                KeyboardFactory.statsPeriods(false)
        );
    }

    /**
     * Sends a new message with channel-wide administrator analytics for the specified period.
     *
     * @param telegramId the administrator's Telegram ID
     * @param period     initial {@link StatsPeriod} to display
     */
    public void showAdminStats(Long telegramId, StatsPeriod period) {
        var stats = statsService.getAdminStats(period);
        sender.sendHtmlMessage(
                telegramId,
                PostMessageFormatter.formatAdminStats(stats),
                KeyboardFactory.statsPeriods(true)
        );
    }

    /**
     * Updates an existing administrator analytics message when a different {@link StatsPeriod} is chosen.
     *
     * @param ctx       originating callback context
     * @param periodArg enum name of the selected {@link StatsPeriod}
     */
    public void handleAdminStatsCallback(CallbackContext ctx, String periodArg) {
        StatsPeriod period = StatsPeriod.valueOf(periodArg);
        var stats = statsService.getAdminStats(period);
        sender.answerCallback(ctx.callbackId(), period.getLabel(), false);
        sender.editHtmlMessage(
                ctx.chatId(),
                ctx.messageId(),
                PostMessageFormatter.formatAdminStats(stats),
                KeyboardFactory.statsPeriods(true)
        );
    }
}