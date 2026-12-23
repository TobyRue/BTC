package io.github.tobyrue.btc.commands;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class FunctionOrListArgumentType implements ArgumentType<List<Identifier>> {

    private static final SimpleCommandExceptionType EMPTY_LIST =
            new SimpleCommandExceptionType(Text.literal("Function list cannot be empty"));
    private static final SimpleCommandExceptionType UNCLOSED_LIST =
            new SimpleCommandExceptionType(Text.literal("Expected ']' at end of function list"));

    private static final Collection<String> EXAMPLES = List.of(
            "minecraft:foo",
            "[minecraft:foo, minecraft:bar]"
    );

    public static FunctionOrListArgumentType functionOrList() {
        return new FunctionOrListArgumentType();
    }

    @SuppressWarnings("unchecked")
    public static <S> List<Identifier> getFunctionIds(CommandContext<S> context, String name) {
        return context.getArgument(name, List.class);
    }

    @Override
    public List<Identifier> parse(StringReader reader) throws CommandSyntaxException {
        List<Identifier> results = new ArrayList<>();

        reader.skipWhitespace();
        if (reader.peek() == '[') {
            reader.expect('[');
            reader.skipWhitespace();

            if (reader.peek() == ']') {
                throw EMPTY_LIST.createWithContext(reader);
            }

            while (true) {
                reader.skipWhitespace();
                results.add(Identifier.fromCommandInputNonEmpty(reader));
                reader.skipWhitespace();

                if (reader.canRead() && reader.peek() == ',') {
                    reader.skip();
                } else if (reader.canRead() && reader.peek() == ']') {
                    reader.skip();
                    break;
                } else {
                    throw UNCLOSED_LIST.createWithContext(reader);
                }
            }
        } else {
            results.add(Identifier.fromCommandInputNonEmpty(reader));
        }

        return results;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context,
            SuggestionsBuilder builder
    ) {
        if (!(context.getSource() instanceof CommandSource source)) {
            return Suggestions.empty();
        }

        String remaining = builder.getRemaining();
        int lastSep = Math.max(remaining.lastIndexOf('['), remaining.lastIndexOf(','));
        String tokenStart = lastSep >= 0 ? remaining.substring(lastSep + 1).stripLeading() : remaining;
        SuggestionsBuilder subBuilder = builder.createOffset(
                builder.getStart() + (remaining.length() - tokenStart.length())
        );

        if (source instanceof ServerCommandSource serverSource) {
            return CommandSource.suggestIdentifiers(
                    serverSource.getServer().getCommandFunctionManager().getAllFunctions(),
                    subBuilder
            );
        }

        return Suggestions.empty();
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }
}