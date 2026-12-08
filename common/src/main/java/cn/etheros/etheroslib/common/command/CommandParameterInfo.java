package cn.etheros.etheroslib.common.command;

import java.util.Objects;

/**
 * 参数结构信息
 *
 * <p>注册阶段由 {@link CommandParameter} 生成的只读视图，只暴露名称与是否可选，
 * 供 {@link CommandErrorHandler} 自行拼装用法提示
 *
 * @author 西博卡兹
 * @since 3.0.0
 */
public final class CommandParameterInfo {

    private final String name;
    private final boolean optional;

    CommandParameterInfo(String name, boolean optional) {
        this.name = Objects.requireNonNull(name, "name");
        this.optional = optional;
    }

    /** 参数名，即 {@link CommandParameter} 声明时的名字 */
    public String name() {
        return name;
    }

    /** 是否可省略 */
    public boolean optional() {
        return optional;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CommandParameterInfo)) {
            return false;
        }
        CommandParameterInfo info = (CommandParameterInfo) other;
        return optional == info.optional && name.equals(info.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, optional);
    }

    @Override
    public String toString() {
        return "CommandParameterInfo{name=" + name + ", optional=" + optional + "}";
    }
}
