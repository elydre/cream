package io.github.elydre.cream;

import io.github.elydre.cream.commands.FlashCommand;
import io.github.elydre.cream.commands.RenameCommand;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;

public class ModCommands {
    public static void initialize() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
                    dispatcher.register(
                        Commands.literal("cream")
                            .then(Commands.literal("flash")
                                .then(Commands.argument("url", StringArgument.string())
                                    .executes(FlashCommand::flash)
                                )
                            )
                            .then(Commands.literal("rename")
                                .then(Commands.argument("name", StringArgument.greedyString())
                                    .executes(RenameCommand::rename)
                                )
                            )
                    );
                }
        );
    }
}
