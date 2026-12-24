package skillcraft;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class SkillAttributes {
    public static final Identifier STRENGTH = Identifier.fromNamespaceAndPath("skillcraft", "strength");
    public static final Identifier HEALTH = Identifier.fromNamespaceAndPath("skillcraft", "health");

    public static final Identifier LIFE_MULTIPLIER = Identifier.fromNamespaceAndPath("skillcraft", "life_multiplier");

    private static final Identifier KNOCKBACK = Identifier.fromNamespaceAndPath("skillcraft", "knockback_immunity");
    private static final Identifier EXPLOSION_KNOCKBACK = Identifier.fromNamespaceAndPath("skillcraft", "explosion_knockback_immunity");

    public static final Identifier ENTITY_REACH = Identifier.fromNamespaceAndPath("skillcraft", "entity_reach");
    public static final Identifier BLOCK_REACH = Identifier.fromNamespaceAndPath("skillcraft", "block_reach");

    private SkillAttributes() {}

    public static void apply(ServerPlayer player) {
        var skills = Skillcraft.state(player);
        set(player, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH,
            Math.min(Integer.MAX_VALUE, Skillcraft.config().entityReach().value(skills.active(Skill.ENTITY_REACH))));
        set(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH,
            Math.min(Integer.MAX_VALUE, Skillcraft.config().blockReach().value(skills.active(Skill.BLOCK_REACH))));
        set(player, Attributes.ATTACK_DAMAGE, STRENGTH, skills.active(Skill.STRENGTH) * Skillcraft.config().strengthPerLevel());
        set(player, Attributes.MAX_HEALTH, HEALTH, skills.active(Skill.HEALTH) * Skillcraft.config().healthPerLevel());
        double multiplier = Math.min(Float.MAX_VALUE, Skillcraft.config().lifeGrowth().multiplier(skills.active(Skill.LIFE_MULTIPLIER)));
        set(player, Attributes.MAX_HEALTH, LIFE_MULTIPLIER, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    public static void applyImmunities(ServerPlayer player) {
        set(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK, Immunity.KNOCKBACK.protects(player) ? 1 : 0);
        set(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, EXPLOSION_KNOCKBACK,
            Immunity.EXPLOSION_KNOCKBACK.protects(player) ? 1 : 0);
    }

    private static void set(ServerPlayer player, Holder<Attribute> type, Identifier id, double amount) {
        set(player, type, id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(ServerPlayer player, Holder<Attribute> type, Identifier id, double amount,
                            AttributeModifier.Operation operation) {
        var attribute = player.getAttribute(type);
        if (attribute == null) return;
        var old = attribute.getModifier(id);
        if (amount == 0) {
            if (old != null) attribute.removeModifier(id);
        } else if (old == null || old.amount() != amount) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }
}

