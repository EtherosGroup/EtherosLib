package cn.etheros.etheroslib.common.command;

/**
 * 命令错误处理器
 *
 * <p>命令框架只做注册、解析与执行，不产生任何面向玩家的文本：错误发生时把
 * {@link CommandErrorContext} 交给处理器，由插件决定提示什么、发到哪里
 * （例如经 Messenger 带前缀发回玩家、写日志或静默）。
 *
 * <p>处理顺序（存在即接管，命中后不再询问后续层级）：
 * <ol>
 *   <li>子命令按 {@link CommandError} 指定的处理器</li>
 *   <li>子命令兜底处理器</li>
 *   <li>命令类实现的处理器</li>
 *   <li>注册表为插件设置的默认处理器</li>
 * </ol>
 *
 * <p>全部缺失时命令失败静默；{@link CommandError#EXECUTION_ERROR} 例外，会原样重抛给服务端记录。
 *
 * @author 西博卡兹
 * @since 2.0.0
 */
@FunctionalInterface
public interface CommandErrorHandler {

    /**
     * 处理错误
     *
     * @param context 错误上下文，字段按错误类型取用
     */
    void onError(CommandErrorContext context);
}
