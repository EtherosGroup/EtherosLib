package cn.etheros.etheroslib.common.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 命令解析与补全
 *
 * <p>执行与补全共用同一棵命令树，平台差异由 CommandSender 抽象承担；
 * 本类只负责解析与执行，失败时把 {@link CommandErrorContext} 交给匹配到的最内层
 * {@link CommandErrorHandler}，不产生任何面向玩家的文本、也不发送消息
 *
 * @author 西博卡兹
 * @since 1.1.0
 */
final class CommandResolver {

    private static final Logger LOGGER = Logger.getLogger("cn.etheros.etheroslib.command");

    private final CommandNode root;
    private final CommandErrorHandler commandErrorHandler;
    private final CommandErrorHandler defaultErrorHandler;

    CommandResolver(CommandNode root, CommandErrorHandler commandErrorHandler,
                    CommandErrorHandler defaultErrorHandler) {
        this.root = Objects.requireNonNull(root, "root");
        this.commandErrorHandler = commandErrorHandler;
        this.defaultErrorHandler = defaultErrorHandler;
    }

    boolean execute(CommandSender sender, String label, String[] args) {
        Objects.requireNonNull(sender, "sender");
        String[] rawArgs = args == null ? new String[0] : args;
        String command = root.name();

        if (!root.isPermitted(sender)) {
            return handle(CommandErrorContext.permissionDenied(sender, command, label,
                    root.path(), root.subCommandNames(), rawArgs, root.permission(), null), root.action(), false);
        }
        CommandNode node = root;
        int index = 0;
        while (index < rawArgs.length) {
            CommandNode child = node.child(rawArgs[index]);
            if (child == null) {
                break;
            }
            if (!child.isPermitted(sender)) {
                CommandAction childAction = child.action();
                return handle(CommandErrorContext.permissionDenied(sender, command, label,
                        child.path(), child.subCommandNames(), rawArgs, child.permission(),
                        childAction == null ? null : childAction.parameterInfos()), childAction, false);
            }
            node = child;
            index++;
        }
        CommandAction action = node.action();
        if (action == null) {
            return handle(CommandErrorContext.noExecutor(sender, command, label,
                    node.path(), node.subCommandNames(), rawArgs), null, false);
        }
        Class<?> senderType = action.senderType();
        if (senderType != null && !senderType.isInstance(sender) && !senderType.isInstance(sender.raw())) {
            CommandError error = isPlayerType(senderType)
                    ? CommandError.PLAYER_ONLY : CommandError.SENDER_MISMATCH;
            return handle(CommandErrorContext.senderMismatch(error, sender, command, label,
                    node.path(), node.subCommandNames(), rawArgs, senderType, action.parameterInfos()), action, false);
        }
        int remaining = rawArgs.length - index;
        int required = action.requiredCount();
        int maximum = action.parameterCount();
        if (remaining < required || remaining > maximum) {
            return handle(CommandErrorContext.invalidArgumentCount(sender, command, label,
                    node.path(), node.subCommandNames(), rawArgs,
                    action.parameterInfos(), required, maximum), action, false);
        }
        Object[] values = new Object[maximum];
        for (int offset = 0; offset < remaining; offset++) {
            CommandParameter parameter = action.parameters().get(offset);
            try {
                values[offset] = parameter.parse(rawArgs[index + offset]);
            } catch (CommandArgumentException exception) {
                return handle(CommandErrorContext.invalidArgument(sender, command, label,
                        node.path(), node.subCommandNames(), rawArgs, action.parameterInfos(),
                        parameter.name(), rawArgs[index + offset], exception.getMessage()), action, false);
            }
        }
        CommandContext context = new CommandContext(sender, command, label, rawArgs, node.path(),
                action.parameters(), values);
        try {
            action.executor().execute(context);
            return true;
        } catch (CommandArgumentException exception) {
            return handle(CommandErrorContext.invalidArgument(sender, command, label,
                    node.path(), node.subCommandNames(), rawArgs, action.parameterInfos(),
                    "", "", exception.getMessage()), action, false);
        } catch (Exception exception) {
            return handle(CommandErrorContext.executionError(sender, command, label,
                    node.path(), node.subCommandNames(), rawArgs, action.parameterInfos(), exception), action, true);
        }
    }

    List<String> suggest(CommandSender sender, String label, String[] args) {
        Objects.requireNonNull(sender, "sender");
        String[] rawArgs = args == null ? new String[0] : args;
        if (!root.isPermitted(sender)) {
            return Collections.emptyList();
        }
        TabContext context = new SimpleTabContext(sender, label, rawArgs);
        CommandNode node = root;
        int relative = 0;
        for (int index = 0; index < rawArgs.length - 1; index++) {
            CommandNode child = node.child(rawArgs[index]);
            if (child != null && child.isPermitted(sender)) {
                node = child;
                relative = 0;
                continue;
            }
            CommandAction action = node.action();
            if (action != null && relative < action.parameterCount()) {
                relative++;
                continue;
            }
            return Collections.emptyList();
        }
        Set<String> candidates = new LinkedHashSet<String>();
        for (CommandNode child : node.childNodes()) {
            if (child.isPermitted(sender)) {
                candidates.add(child.name());
            }
        }
        CommandAction action = node.action();
        if (action != null && relative < action.parameterCount()) {
            candidates.addAll(action.suggest(relative, context));
        }
        return TabResult.merge(candidates, context.current());
    }

    /**
     * 交给匹配到的处理器；命中后由处理器全权负责，框架不再发送任何内容
     *
     * @param rethrowWhenUnhandled 无处理器时是否把异常原样抛给服务端（仅执行异常）
     */
    private boolean handle(CommandErrorContext context, CommandAction action, boolean rethrowWhenUnhandled) {
        CommandErrorHandler handler = resolve(context.error(), action);
        if (handler == null) {
            if (rethrowWhenUnhandled) {
                Throwable exception = context.exception();
                if (exception instanceof RuntimeException) {
                    throw (RuntimeException) exception;
                }
                throw new IllegalStateException(exception);
            }
            return false;
        }
        try {
            handler.onError(context);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "命令错误处理器抛出异常：" + context.error(), exception);
        }
        return false;
    }

    private CommandErrorHandler resolve(CommandError error, CommandAction action) {
        if (action != null) {
            CommandErrorHandler handler = action.handler(error);
            if (handler != null) {
                return handler;
            }
            if (action.fallbackHandler() != null) {
                return action.fallbackHandler();
            }
        }
        if (commandErrorHandler != null) {
            return commandErrorHandler;
        }
        return defaultErrorHandler;
    }

    private boolean isPlayerType(Class<?> type) {
        String simpleName = type.getSimpleName();
        return "Player".equals(simpleName) || "ProxiedPlayer".equals(simpleName);
    }
}
