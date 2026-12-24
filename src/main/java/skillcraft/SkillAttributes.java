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

    private SkillAttributes() {}

    public static void apply(ServerPlayer player) {
        var skills = Skillcraft.state(player);
        set(player, Attributes.ATTACK_DAMAGE, STRENGTH, skills.active(Skill.STRENGTH));
        set(player, Attributes.MAX_HEALTH, HEALTH, skills.active(Skill.HEALTH) * 5);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void set(ServerPlayer player, Holder<Attribute> type, Identifier id, double amount) {
        var attribute = player.getAttribute(type);
        if (attribute == null) return;
        var old = attribute.getModifier(id);
        if (amount == 0) {
            if (old != null) attribute.removeModifier(id);
        } else if (old == null || old.amount() != amount) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
