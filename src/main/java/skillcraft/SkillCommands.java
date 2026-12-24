package skillcraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class SkillCommands {
    private SkillCommands() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
            dispatcher.register(Commands.literal("skillcraft").requires(FreeUpgrades::canManage)
                .then(operation(true)).then(operation(false))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> operation(boolean lock) {
        var target = Commands.argument("player", EntityArgument.player())
            .then(Commands.literal("freeupgrades").executes(context ->
                FreeUpgrades.setAccess(context.getSource(), EntityArgument.getPlayer(context, "player"), !lock)));
        for (Skill skill : Skill.values()) target.then(skillTarget(skill.id(), skill, lock));
        target.then(skillTarget("all", null, lock));
        for (DustAccess dust : DustAccess.values()) {
            target.then(dustTarget(dust.id, dust, DustAccess.WHOLE, lock)
                .then(dustTarget("flight", dust, DustAccess.FLIGHT, lock))
                .then(dustTarget("invulnerability", dust, DustAccess.INVULNERABILITY, lock))
                .then(dustTarget(dust == DustAccess.WORLDLY ? "copy" : "erase", dust, DustAccess.ACTION, lock)));
        }
        return Commands.literal(lock ? "lock" : "unlock").then(target);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> skillTarget(String id, Skill skill, boolean lock) {
        var node = Commands.literal(id).executes(context ->
            restrict(context.getSource(), EntityArgument.getPlayer(context, "player"), skill, lock ? -1 : 0));
        if (lock) {
            node.then(Commands.argument("level", IntegerArgumentType.integer(1)).executes(context ->
                restrict(context.getSource(), EntityArgument.getPlayer(context, "player"), skill,
                    IntegerArgumentType.getInteger(context, "level"))));
        }
        if (skill == Skill.IMMUNITY) {
            for (Immunity option : Immunity.OPTIONS) {
                node.then(Commands.literal(option.name().toLowerCase(java.util.Locale.ROOT)).executes(context -> {
                    var player = EntityArgument.getPlayer(context, "player");
                    Skillcraft.state(player).lockImmunity(option, lock);
                    Skillcraft.refreshSkill(player, Skill.IMMUNITY);
                    return complete(context.getSource(), player, option.title, lock);
                }));
            }
        }
        return node;
    }

    private static int restrict(CommandSourceStack source, ServerPlayer player, Skill skill, int level) {
        if (skill == null) {
            for (Skill entry : Skill.values()) restrictSkill(player, entry, level);
        } else {
            restrictSkill(player, skill, level);
        }
        Skillcraft.payRefund(player);
        return complete(source, player, skill == null ? "全部技能" : skill.title, level != 0);
    }

    private static void restrictSkill(ServerPlayer player, Skill skill, int level) {
        Skillcraft.state(player).restrict(skill, Math.min(level, Skillcraft.config().maxLevel(skill) + 1));
        Skillcraft.refreshSkill(player, skill);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> dustTarget(
            String id, DustAccess dust, int ability, boolean lock) {
        return Commands.literal(id).executes(context -> {
            var player = EntityArgument.getPlayer(context, "player");
            dust.setLocked(Skillcraft.state(player), ability, lock);
            if (dust == DustAccess.WORLDLY) Creation.refreshFor(player);
            return complete(context.getSource(), player, ability == DustAccess.WHOLE ? dust.id : dust.id + " " + id, lock);
        });
    }

    private static int complete(CommandSourceStack source, ServerPlayer player, String name, boolean lock) {
        Skillcraft.sync(player);
        source.sendSuccess(() -> Component.literal(lock ? "已锁定 " : "已解锁 ")
            .append(player.getDisplayName()).append(" 的 " + name), false);
        return 1;
    }
}
