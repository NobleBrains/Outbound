package net.noblebrains.outbound.compat;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.permissions.PermissionCheck;
//? if >=26.4 {
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.StringArgument;
//?} else {
/*import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
*///?}

/**
 * Collects API differences between the supported Minecraft versions, so the rest of the code
 * can stay free of Stonecutter version checks.
 */
public final class VersionCompat {

    /** Permission level 2 (game masters / operators). */
    public static final PermissionCheck GAMEMASTERS =
            //? if >=26.4 {
            CommandPermissionLevels.LEVEL_GAMEMASTERS;
            //?} else {
            /*Commands.LEVEL_GAMEMASTERS;
            *///?}

    private VersionCompat() {
    }

    // Since 26.4, Commands.argument only accepts Minecraft's own argument types, not raw Brigadier ones.

    public static ArgumentType<Boolean> bool() {
        //? if >=26.4 {
        return BooleanArgument.bool();
        //?} else {
        /*return BoolArgumentType.bool();
        *///?}
    }

    public static boolean getBool(CommandContext<?> context, String name) {
        //? if >=26.4 {
        return BooleanArgument.getBool(context, name);
        //?} else {
        /*return BoolArgumentType.getBool(context, name);
        *///?}
    }

    public static ArgumentType<String> greedyString() {
        //? if >=26.4 {
        return StringArgument.greedyString();
        //?} else {
        /*return StringArgumentType.greedyString();
        *///?}
    }

    public static String getString(CommandContext<?> context, String name) {
        //? if >=26.4 {
        return StringArgument.getString(context, name);
        //?} else {
        /*return StringArgumentType.getString(context, name);
        *///?}
    }
}
