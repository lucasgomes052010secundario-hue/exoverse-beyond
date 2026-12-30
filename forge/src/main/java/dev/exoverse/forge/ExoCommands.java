package dev.exoverse.forge;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.exoverse.core.astro.Body;
import dev.exoverse.core.astro.Orbits;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

final class ExoCommands {
    private ExoCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("exo")
            .then(Commands.literal("orbit")
                .then(bodyArg("body")
                    .then(Commands.argument("altitude_km", DoubleArgumentType.doubleArg(0, 1e7))
                        .executes(ExoCommands::orbit))))
            .then(Commands.literal("transfer")
                .then(bodyArg("from").then(bodyArg("to").executes(ExoCommands::transfer)))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> bodyArg(String n) {
        return Commands.argument(n, StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(
                Arrays.stream(Body.values()).map(x -> x.name().toLowerCase(Locale.ROOT)), b));
    }

    private static Body body(CommandContext<CommandSourceStack> c, String name) {
        try {
            return Body.valueOf(StringArgumentType.getString(c, name).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int orbit(CommandContext<CommandSourceStack> c) {
        Body b = body(c, "body");
        if (b == null) { c.getSource().sendFailure(Component.literal("Unknown body")); return 0; }
        double alt = DoubleArgumentType.getDouble(c, "altitude_km") * 1000;
        return reply(c, String.format(Locale.ROOT,
                "%s: orbit %.0f m/s, escape %.0f m/s, period %.1f min, pressure %.3g Pa, surface g %.2f m/s^2",
                b.displayName, Orbits.circularVelocity(b, alt), Orbits.escapeVelocity(b, alt),
                Orbits.period(b.mu, b.radius + alt) / 60, b.pressureAt(alt), b.surfaceGravity()));
    }

    private static int transfer(CommandContext<CommandSourceStack> c) {
        Body from = body(c, "from"), to = body(c, "to");
        if (from == null || to == null || from == to || from.parent == null || from.parent != to.parent) {
            c.getSource().sendFailure(Component.literal("Pick two different bodies that orbit the same parent"));
            return 0;
        }
        var t = Orbits.hohmann(from.parent.mu, from.orbitRadius, to.orbitRadius);
        return reply(c, String.format(Locale.ROOT,
                "Hohmann %s -> %s: heliocentric dv %.0f m/s, %.1f days (escape and capture not included)",
                from.displayName, to.displayName, t.totalDv(), t.seconds() / 86400));
    }
}
