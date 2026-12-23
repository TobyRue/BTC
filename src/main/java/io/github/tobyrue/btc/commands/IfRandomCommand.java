package io.github.tobyrue.btc.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.ArgumentTypes;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.function.CommandFunctionManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.apache.logging.log4j.core.jmx.Server;

import java.util.List;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class IfRandomCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("ifrand")
                .requires(source -> source.hasPermissionLevel(2))
                        .then(argument("chance", FloatArgumentType.floatArg(0, 1))
                            .then(literal("run")
                                    .then(argument("functions", FunctionOrListArgumentType.functionOrList())
                                            .executes(ctx -> {
                                                ServerCommandSource source = ctx.getSource();
                                                MinecraftServer server = source.getServer();
                                                CommandFunctionManager fnManager = server.getCommandFunctionManager();
                                                List<Identifier> functions = FunctionOrListArgumentType.getFunctionIds(ctx, "functions");
                                                Random random = source.getPlayerOrThrow().getRandom();
                                                Identifier selected = functions.get(random.nextInt(functions.size()));
                                                float chance = FloatArgumentType.getFloat(ctx, "chance");
                                                if (random.nextFloat() < chance) {
                                                    fnManager.getFunction(selected).ifPresent(function -> {
                                                        fnManager.execute(function, source);
                                                    });
                                                }
                                                return 1;
                                            })
                                    )
                            )
                        )
        );
    }
}
