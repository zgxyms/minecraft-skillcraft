package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class Repair {
    private Repair() {}

    public static void tick(ServerPlayer player) {
        int level = Skillcraft.state(player).active(Skill.REPAIR);
        if (level == 0 || player.isSpectator()) return;

        boolean changed = restore(player.getMainHandItem(), level);
        changed |= restore(player.getOffhandItem(), level);
        if (changed) player.getInventory().setChanged();
    }

    private static boolean restore(ItemStack stack, int level) {
        if (!stack.isDamageableItem() || stack.getDamageValue() <= 0) return false;
        long restored = ((long) stack.getMaxDamage() * level + 99L) / 100L;
        stack.setDamageValue((int) Math.max(0L, stack.getDamageValue() - restored));
        return true;
    }
}
