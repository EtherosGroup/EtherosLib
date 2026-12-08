package cn.etheros.etheroslib.common.command;

import cn.etheros.etheroslib.common.command.annotation.CommandHandler;
import cn.etheros.etheroslib.common.command.annotation.SubCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 错误处理只暴露结构化上下文，框架不产生也不发送任何文本。
 *
 * <p>处理器是静态嵌套类，收集结果写入 {@link #SINK}，每个用例前清空。
 */
class CommandErrorTest {

    private static final List<String> SINK = new ArrayList<String>();

    private final FakeCommandSender sender = new FakeCommandSender();

    @BeforeEach
    void reset() {
        SINK.clear();
    }

    private CommandErrorHandler recorder() {
        return context -> SINK.add(String.valueOf(context.error()));
    }

    private static String structure(List<CommandParameterInfo> parameters) {
        StringBuilder builder = new StringBuilder();
        for (CommandParameterInfo parameter : parameters) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(parameter.name()).append(parameter.optional() ? "(optional)" : "(required)");
        }
        return builder.toString();
    }

    @Test
    void playerOnlyDeliversContext() {
        CommandDefinition definition = CommandHandlerParser.parse(new PlayerOnlyHandler(),
                context -> SINK.add("playerOnly:" + context.requiredSenderType().getSimpleName()
                        + ":" + context.path() + ":" + structure(context.parameters())));
        definition.execute(sender, "test", new String[]{"info"});
        assertEquals(Collections.singletonList("playerOnly:Player:[info]:"), SINK);
        assertEquals(Collections.emptyList(), sender.messages);
    }

    @Test
    void playerOnlyExecutesForPlayer() {
        sender.raw = new Player();
        CommandDefinition definition = CommandHandlerParser.parse(new PlayerOnlyHandler(), recorder());
        assertTrue(definition.execute(sender, "test", new String[]{"info"}));
        assertEquals(Collections.emptyList(), SINK);
    }

    @Test
    void senderMismatchIsDistinctFromPlayerOnly() {
        CommandDefinition definition = CommandHandlerParser.parse(new RawSenderHandler(), context ->
                SINK.add(context.error() + ":" + context.requiredSenderType().getSimpleName()));
        definition.execute(sender, "test", new String[]{"info"});
        assertEquals(Collections.singletonList("SENDER_MISMATCH:CustomSender"), SINK);
    }

    @Test
    void permissionDenialDeliversContext() {
        CommandDefinition definition = CommandHandlerParser.parse(new PermissionHandler(), context ->
                SINK.add(context.error() + ":" + context.permission() + ":" + context.path()));
        definition.execute(sender, "test", new String[]{"locked"});
        assertEquals(Collections.singletonList("NO_PERMISSION:secret.use:[locked]"), SINK);
    }

    @Test
    void rootPermissionDenialCarriesSubCommands() {
        CommandDefinition definition = CommandHandlerParser.parse(new RootPermittedHandler(), context ->
                SINK.add(context.error() + "|" + context.permission() + "|" + context.subCommands()
                        + "|" + structure(context.parameters())));
        definition.execute(new FakeCommandSender(), "test", new String[]{"info"});
        assertEquals(Collections.singletonList("NO_PERMISSION|root.use|[info, other]|"), SINK);
    }

    @Test
    void specExactHandlerWinsOverCatchAll() {
        CommandDefinition definition = CommandHandlerParser.parse(new ExactHandler(), recorder());
        definition.execute(sender, "test", new String[]{"locked"});
        assertEquals(Collections.singletonList("exact"), SINK);
    }

    @Test
    void specCatchAllHandlerAppliesWhenNoExactHandler() {
        CommandDefinition definition = CommandHandlerParser.parse(new CatchAllHandler(), recorder());
        definition.execute(sender, "test", new String[]{"locked"});
        assertEquals(Collections.singletonList("fallback"), SINK);
    }

    @Test
    void classHandlerAppliesOverGlobal() {
        CommandDefinition definition = CommandHandlerParser.parse(new ClassHandler(), recorder());
        definition.execute(sender, "test", new String[]{"locked"});
        assertEquals(Collections.singletonList("class:NO_PERMISSION"), SINK);
    }

    @Test
    void globalHandlerAppliesWhenNothingElseMatches() {
        CommandDefinition definition = CommandHandlerParser.parse(new PlayerOnlyHandler(), recorder());
        definition.execute(sender, "test", new String[]{"info"});
        assertEquals(Collections.singletonList("PLAYER_ONLY"), SINK);
    }

    @Test
    void missingHandlerIsSilent() {
        CommandDefinition definition = CommandHandlerParser.parse(new PermissionHandler());
        assertFalse(definition.execute(sender, "test", new String[]{"locked"}));
        assertEquals(Collections.emptyList(), sender.messages);
        assertEquals(Collections.emptyList(), SINK);
    }

    @Test
    void invalidArgumentDeliversParameterData() {
        CommandDefinition definition = CommandHandlerParser.parse(new InspectHandler(), context ->
                SINK.add(context.argumentName() + "|" + context.argumentInput() + "|" + context.detail()
                        + "|" + structure(context.parameters())));
        definition.execute(sender, "test", new String[]{"num", "abc"});
        assertEquals(Collections.singletonList("amount|abc|不是整数|amount(required)"), SINK);
    }

    @Test
    void invalidArgumentCountDeliversParameterStructure() {
        CommandDefinition definition = CommandHandlerParser.parse(new InspectHandler(), context ->
                SINK.add(structure(context.parameters()) + "|"
                        + context.minArguments() + "-" + context.maxArguments()));
        definition.execute(sender, "test", new String[]{"range"});
        assertEquals(Collections.singletonList("a(required), b(optional)|1-2"), SINK);
    }

    @Test
    void parameterStructureRespectsDeclarationOrder() {
        CommandDefinition definition = CommandHandlerParser.parse(new InspectHandler(), context ->
                SINK.add(structure(context.parameters()) + "|"
                        + context.minArguments() + "-" + context.maxArguments()));
        definition.execute(sender, "test", new String[]{"mixed", "x", "y", "z"});
        assertEquals(Collections.singletonList("first(optional), second(required)|1-2"), SINK);
    }

    @Test
    void noExecutorDeliversPathAndSubCommands() {
        CommandDefinition definition = CommandHandlerParser.parse(new GroupHandler(), context ->
                SINK.add(context.error() + "|" + context.path() + "|" + context.subCommands()
                        + "|" + structure(context.parameters())));
        definition.execute(sender, "test", new String[]{"admin"});
        assertEquals(Collections.singletonList("NO_EXECUTOR|[admin]|[reload, status]|"), SINK);
    }

    @Test
    void executionErrorRethrowsWithoutHandler() {
        CommandDefinition definition = CommandHandlerParser.parse(new BoomHandler());
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> definition.execute(sender, "test", new String[]{"fail"}));
        assertEquals("boom", exception.getMessage());
    }

    @Test
    void checkedExecutionErrorRethrowsAsIllegalState() {
        CommandDefinition definition = CommandHandlerParser.parse(new BoomHandler());
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> definition.execute(sender, "test", new String[]{"checked"}));
        assertEquals("checked", exception.getCause().getMessage());
    }

    @Test
    void executionErrorUsesSpecHandlerWithoutRethrow() {
        CommandDefinition definition = CommandHandlerParser.parse(new BoomHandler());
        assertFalse(definition.execute(sender, "test", new String[]{"custom"}));
        assertEquals(Collections.singletonList("handled:boom"), SINK);
    }

    @Test
    void executionErrorUsesClassHandler() {
        CommandDefinition definition = CommandHandlerParser.parse(new ClassExecutionErrorHandler());
        assertFalse(definition.execute(sender, "test", new String[]{"fail"}));
        assertEquals(Collections.singletonList("class:EXECUTION_ERROR"), SINK);
    }

    @Test
    void throwingHandlerIsLoggedAndSwallowed() {
        CommandDefinition definition = CommandHandlerParser.parse(new BrokenHandler(), recorder());
        assertFalse(definition.execute(sender, "test", new String[]{"info"}));
        assertEquals(Collections.emptyList(), sender.messages);
        assertEquals(Collections.emptyList(), SINK);
    }

    @Test
    void i18nStyleContextCanBuildOwnText() {
        CommandDefinition chinese = CommandHandlerParser.parse(new InspectHandler(), context ->
                SINK.add("参数无效：" + context.argumentName() + "：" + context.detail()));
        chinese.execute(sender, "test", new String[]{"num", "abc"});

        CommandDefinition english = CommandHandlerParser.parse(new InspectHandler(), context ->
                SINK.add("Invalid argument: " + context.argumentName() + ": " + context.detail()));
        english.execute(new FakeCommandSender(), "test", new String[]{"num", "abc"});

        assertEquals(java.util.Arrays.asList("参数无效：amount：不是整数",
                "Invalid argument: amount: 不是整数"), SINK);
    }

    @Test
    void unknownArgumentNameIsRejected() {
        CommandDefinition definition = CommandHandlerParser.parse(new UnknownArgumentHandler());
        assertThrows(IllegalArgumentException.class,
                () -> definition.execute(sender, "test", new String[]{"info", "x"}));
    }

    @Test
    void typedArgumentRejectsMismatch() {
        CommandDefinition definition = CommandHandlerParser.parse(new TypedArgumentHandler());
        assertThrows(IllegalArgumentException.class,
                () -> definition.execute(sender, "test", new String[]{"num", "42"}));
    }

    @Test
    void optionalArgumentIsNullWhenMissing() {
        CommandDefinition definition = CommandHandlerParser.parse(new TypedArgumentHandler());
        assertTrue(definition.execute(sender, "test", new String[]{"opt"}));
    }

    public static final class Player {
    }

    public static final class CustomSender {
    }

    @CommandHandler(name = "who")
    public static final class PlayerOnlyHandler {

        @SubCommand("info")
        public SubCommandSpec info() {
            return SubCommandSpec.builder()
                    .sender(Player.class)
                    .execute(context -> context.sender(Player.class))
                    .build();
        }
    }

    @CommandHandler(name = "rawonly")
    public static final class RawSenderHandler {

        @SubCommand("info")
        public SubCommandSpec info() {
            return SubCommandSpec.builder()
                    .sender(CustomSender.class)
                    .execute(context -> {
                    })
                    .build();
        }
    }

    @CommandHandler(name = "root", permission = "root.use")
    public static final class RootPermittedHandler {

        @SubCommand("info")
        public SubCommandSpec info() {
            return SubCommandSpec.of(context -> {
            });
        }

        @SubCommand("other")
        public SubCommandSpec other() {
            return SubCommandSpec.of(context -> {
            });
        }
    }

    @CommandHandler(name = "perm")
    public static final class PermissionHandler {

        @SubCommand(value = "locked", permission = "secret.use")
        public SubCommandSpec locked() {
            return SubCommandSpec.of(context -> {
            });
        }
    }

    @CommandHandler(name = "exact")
    public static final class ExactHandler {

        @SubCommand(value = "locked", permission = "secret.use")
        public SubCommandSpec locked() {
            return SubCommandSpec.builder()
                    .onError(CommandError.NO_PERMISSION, context -> SINK.add("exact"))
                    .onError(context -> SINK.add("fallback"))
                    .execute(context -> {
                    })
                    .build();
        }
    }

    @CommandHandler(name = "catchall")
    public static final class CatchAllHandler {

        @SubCommand(value = "locked", permission = "secret.use")
        public SubCommandSpec locked() {
            return SubCommandSpec.builder()
                    .onError(context -> SINK.add("fallback"))
                    .execute(context -> {
                    })
                    .build();
        }
    }

    @CommandHandler(name = "class")
    public static final class ClassHandler implements CommandErrorHandler {

        @SubCommand(value = "locked", permission = "secret.use")
        public SubCommandSpec locked() {
            return SubCommandSpec.of(context -> {
            });
        }

        @Override
        public void onError(CommandErrorContext context) {
            SINK.add("class:" + context.error());
        }
    }

    @CommandHandler(name = "inspect")
    public static final class InspectHandler {

        @SubCommand("num")
        public SubCommandSpec num() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.required("amount", Integer.class))
                    .execute(context -> {
                    })
                    .build();
        }

        @SubCommand("range")
        public SubCommandSpec range() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.required("a", String.class))
                    .parameter(CommandParameter.optional("b", String.class))
                    .execute(context -> {
                    })
                    .build();
        }

        @SubCommand("mixed")
        public SubCommandSpec mixed() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.optional("first", String.class))
                    .parameter(CommandParameter.required("second", String.class))
                    .execute(context -> {
                    })
                    .build();
        }
    }

    @CommandHandler(name = "group")
    public static final class GroupHandler {

        @SubCommand("admin reload")
        public SubCommandSpec reload() {
            return SubCommandSpec.of(context -> {
            });
        }

        @SubCommand("admin status")
        public SubCommandSpec status() {
            return SubCommandSpec.of(context -> {
            });
        }
    }

    @CommandHandler(name = "boom")
    public static final class BoomHandler {

        @SubCommand("fail")
        public SubCommandSpec fail() {
            return SubCommandSpec.of(context -> {
                throw new IllegalStateException("boom");
            });
        }

        @SubCommand("custom")
        public SubCommandSpec custom() {
            return SubCommandSpec.builder()
                    .onError(CommandError.EXECUTION_ERROR,
                            context -> SINK.add("handled:" + context.exception().getMessage()))
                    .execute(context -> {
                        throw new IllegalStateException("boom");
                    })
                    .build();
        }

        @SubCommand("checked")
        public SubCommandSpec checked() {
            return SubCommandSpec.of(context -> {
                throw new Exception("checked");
            });
        }
    }

    @CommandHandler(name = "classboom")
    public static final class ClassExecutionErrorHandler implements CommandErrorHandler {

        @SubCommand("fail")
        public SubCommandSpec fail() {
            return SubCommandSpec.of(context -> {
                throw new IllegalStateException("boom");
            });
        }

        @Override
        public void onError(CommandErrorContext context) {
            SINK.add("class:" + context.error());
        }
    }

    @CommandHandler(name = "broken")
    public static final class BrokenHandler {

        @SubCommand("info")
        public SubCommandSpec info() {
            return SubCommandSpec.builder()
                    .sender(Player.class)
                    .onError(CommandError.PLAYER_ONLY, context -> {
                        throw new RuntimeException("handler boom");
                    })
                    .execute(context -> {
                    })
                    .build();
        }
    }

    @CommandHandler(name = "unknown")
    public static final class UnknownArgumentHandler {

        @SubCommand("info")
        public SubCommandSpec info() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.required("value", String.class))
                    .execute(context -> context.argument("nope"))
                    .build();
        }
    }

    @CommandHandler(name = "typed")
    public static final class TypedArgumentHandler {

        @SubCommand("num")
        public SubCommandSpec num() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.required("n", Integer.class))
                    .execute(context -> context.argument("n", String.class))
                    .build();
        }

        @SubCommand("opt")
        public SubCommandSpec opt() {
            return SubCommandSpec.builder()
                    .parameter(CommandParameter.optional("x", String.class))
                    .execute(context -> {
                    })
                    .build();
        }
    }
}
