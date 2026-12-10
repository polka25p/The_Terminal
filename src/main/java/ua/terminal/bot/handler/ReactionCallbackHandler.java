package ua.terminal.bot.handler;

import ua.terminal.bot.view.KeyboardFactory;
import ua.terminal.bot.MessageSender;
import ua.terminal.model.dto.CallbackContext;
import ua.terminal.model.enums.ReactionType;
import ua.terminal.service.ReactionService;

import java.util.Map;

/**
 * Handles inline reaction button clicks on published channel posts and refreshes
 * the message's reaction counters in place.
 */
public class ReactionCallbackHandler {

    private final MessageSender sender;
    private final ReactionService reactionService;
    private final String channelUsername;

    /**
     * Creates a new {@code ReactionCallbackHandler}.
     *
     * @param sender          outbound Telegram {@link MessageSender}
     * @param reactionService service managing reaction persistence and aggregation
     * @param channelUsername target public channel handle where reaction keyboards are updated
     */
    public ReactionCallbackHandler(MessageSender sender, ReactionService reactionService, String channelUsername) {
        this.sender = sender;
        this.reactionService = reactionService;
        this.channelUsername = channelUsername;
    }

    /**
     * Toggles the user's reaction on a channel post and updates the inline keyboard counters.
     *
     * @param ctx         originating callback context
     * @param postId      the unique ID of the published post
     * @param reactionArg enum name of the selected {@link ReactionType}
     */
    public void handleReaction(CallbackContext ctx, Long postId, String reactionArg) {
        ReactionType type = ReactionType.valueOf(reactionArg);
        Map<ReactionType, Integer> updatedCounts =
                reactionService.toggleAndGetCounts(postId, ctx.userId(), type);

        sender.answerCallback(ctx.callbackId(), "Ваш голос " + type.getEmoji() + " враховано!", false);
        sender.editMessageReplyMarkup(
                channelUsername,
                ctx.messageId(),
                KeyboardFactory.channelReactions(postId, updatedCounts)
        );
    }
}