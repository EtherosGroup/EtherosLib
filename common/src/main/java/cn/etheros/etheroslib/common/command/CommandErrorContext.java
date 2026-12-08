package cn.etheros.etheroslib.common.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 命令错误上下文
 *
 * <p>框架拒绝执行或执行失败时构造，交给 {@link CommandErrorHandler} 处理。
 * 本类只承载结构化数据，不产生任何面向玩家的文本。
 *
 * <p>字段按错误类型取用，不适用的字段为空串、null、0 或空列表：
 *
 * <ul>
 *   <li>{@link CommandError#NO_PERMISSION}：{@link #permission()}</li>
 *   <li>{@link CommandError#PLAYER_ONLY}、{@link CommandError#SENDER_MISMATCH}：{@link #requiredSenderType()}</li>
 *   <li>{@link CommandError#NO_EXECUTOR}：{@link #path()} 与 {@link #subCommands()}，表示该节点只能继续输入子命令</li>
 *   <li>{@link CommandError#INVALID_ARGUMENT_COUNT}：{@link #parameters()}、{@link #minArguments()}、{@link #maxArguments()}</li>
 *   <li>{@link CommandError#INVALID_ARGUMENT}：{@link #argumentName()}、{@link #argumentInput()}、{@link #detail()}</li>
 *   <li>{@link CommandError#EXECUTION_ERROR}：{@link #exception()}</li>
 * </ul>
 *
 * <p>所有错误类型都可用 {@link #command()}、{@link #label()}、{@link #path()}、{@link #args()}
 * 与 {@link #subCommands()} 拼装提示或 i18n key
 *
 * @author 西博卡兹
 * @since 2.0.0
 */
public final class CommandErrorContext {

    private final CommandError error;
    private final CommandSender sender;
    private final String command;
    private final String label;
    private final List<String> path;
    private final List<String> subCommands;
    private final String[] args;
    private final String permission;
    private final Class<?> requiredSenderType;
    private final List<CommandParameterInfo> parameters;
    private final int minArguments;
    private final int maxArguments;
    private final String argumentName;
    private final String argumentInput;
    private final String detail;
    private final Throwable exception;

    private CommandErrorContext(CommandError error, CommandSender sender, String command, String label,
                                List<String> path, List<String> subCommands, String[] args, String permission,
                                Class<?> requiredSenderType, List<CommandParameterInfo> parameters,
                                int minArguments, int maxArguments, String argumentName, String argumentInput,
                                String detail, Throwable exception) {
        this.error = Objects.requireNonNull(error, "error");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.command = command == null ? "" : command;
        this.label = label == null ? this.command : label;
        this.path = Collections.unmodifiableList(new ArrayList<String>(
                path == null ? Collections.<String>emptyList() : path));
        this.subCommands = Collections.unmodifiableList(new ArrayList<String>(
                subCommands == null ? Collections.<String>emptyList() : subCommands));
        this.args = args == null ? new String[0] : args.clone();
        this.permission = permission == null ? "" : permission;
        this.requiredSenderType = requiredSenderType;
        this.parameters = Collections.unmodifiableList(new ArrayList<CommandParameterInfo>(
                parameters == null ? Collections.<CommandParameterInfo>emptyList() : parameters));
        this.minArguments = minArguments;
        this.maxArguments = maxArguments;
        this.argumentName = argumentName == null ? "" : argumentName;
        this.argumentInput = argumentInput == null ? "" : argumentInput;
        this.detail = detail == null ? "" : detail;
        this.exception = exception;
    }

    static CommandErrorContext permissionDenied(CommandSender sender, String command, String label,
                                                List<String> path, List<String> subCommands, String[] args,
                                                String permission, List<CommandParameterInfo> parameters) {
        return new CommandErrorContext(CommandError.NO_PERMISSION, sender, command, label, path, subCommands, args,
                permission, null, parameters, 0, 0, "", "", "", null);
    }

    static CommandErrorContext senderMismatch(CommandError error, CommandSender sender, String command, String label,
                                              List<String> path, List<String> subCommands, String[] args,
                                              Class<?> requiredSenderType, List<CommandParameterInfo> parameters) {
        return new CommandErrorContext(error, sender, command, label, path, subCommands, args,
                "", requiredSenderType, parameters, 0, 0, "", "", "", null);
    }

    static CommandErrorContext noExecutor(CommandSender sender, String command, String label,
                                          List<String> path, List<String> subCommands, String[] args) {
        return new CommandErrorContext(CommandError.NO_EXECUTOR, sender, command, label, path, subCommands, args,
                "", null, null, 0, 0, "", "", "", null);
    }

    static CommandErrorContext invalidArgumentCount(CommandSender sender, String command, String label,
                                                    List<String> path, List<String> subCommands, String[] args,
                                                    List<CommandParameterInfo> parameters, int min, int max) {
        return new CommandErrorContext(CommandError.INVALID_ARGUMENT_COUNT, sender, command, label, path, subCommands,
                args, "", null, parameters, min, max, "", "", "", null);
    }

    static CommandErrorContext invalidArgument(CommandSender sender, String command, String label,
                                               List<String> path, List<String> subCommands, String[] args,
                                               List<CommandParameterInfo> parameters, String argumentName,
                                               String argumentInput, String detail) {
        return new CommandErrorContext(CommandError.INVALID_ARGUMENT, sender, command, label, path, subCommands, args,
                "", null, parameters, 0, 0, argumentName, argumentInput, detail, null);
    }

    static CommandErrorContext executionError(CommandSender sender, String command, String label,
                                              List<String> path, List<String> subCommands, String[] args,
                                              List<CommandParameterInfo> parameters, Throwable exception) {
        return new CommandErrorContext(CommandError.EXECUTION_ERROR, sender, command, label, path, subCommands, args,
                "", null, parameters, 0, 0, "", "", "", exception);
    }

    /** 错误类型 */
    public CommandError error() {
        return error;
    }

    /** 执行者 */
    public CommandSender sender() {
        return sender;
    }

    /** 命令名 */
    public String command() {
        return command;
    }

    /** 实际输入的命令标签，可能为别名 */
    public String label() {
        return label;
    }

    /** 已匹配的子命令路径，命令级错误为空列表 */
    public List<String> path() {
        return path;
    }

    /**
     * 错误所在节点的直接子命令名，使用规范名而非别名，按字典序排序
     *
     * <p>节点没有子命令时为空列表；{@link CommandError#NO_EXECUTOR} 时即唯一可继续输入的候选项
     */
    public List<String> subCommands() {
        return subCommands;
    }

    /** 原始参数，含子命令段 */
    public String[] args() {
        return args.clone();
    }

    /** 缺失的权限；仅 {@link CommandError#NO_PERMISSION} 有值 */
    public String permission() {
        return permission;
    }

    /** 要求的发送者类型；仅 {@link CommandError#PLAYER_ONLY}、{@link CommandError#SENDER_MISMATCH} 有值 */
    public Class<?> requiredSenderType() {
        return requiredSenderType;
    }

    /**
     * 错误所在节点的参数结构，按声明顺序
     *
     * <p>节点没有执行器（{@link CommandError#NO_EXECUTOR}）或错误发生在根节点权限校验时为空列表
     */
    public List<CommandParameterInfo> parameters() {
        return parameters;
    }

    /** 参数数量下限，等于必选参数个数；仅 {@link CommandError#INVALID_ARGUMENT_COUNT} 有效 */
    public int minArguments() {
        return minArguments;
    }

    /** 参数数量上限，等于参数总数；仅 {@link CommandError#INVALID_ARGUMENT_COUNT} 有效 */
    public int maxArguments() {
        return maxArguments;
    }

    /** 解析失败的参数名；仅 {@link CommandError#INVALID_ARGUMENT} 有值 */
    public String argumentName() {
        return argumentName;
    }

    /** 解析失败的原始输入；仅 {@link CommandError#INVALID_ARGUMENT} 有值 */
    public String argumentInput() {
        return argumentInput;
    }

    /** 解析失败原因，由参数类型给出；仅 {@link CommandError#INVALID_ARGUMENT} 有值 */
    public String detail() {
        return detail;
    }

    /** 执行器异常；仅 {@link CommandError#EXECUTION_ERROR} 有值 */
    public Throwable exception() {
        return exception;
    }
}
