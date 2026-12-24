package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

abstract class DustUse extends Item {
    private static final int HOLD_TICKS = 20;

    DustUse(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator() || !player.isAlive()) return InteractionResult.PASS;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return HOLD_TICKS;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        return redeem(stack, user, remaining <= 0 ? stack.getCount() : 1);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        redeem(stack, user, stack.getCount());
        return stack;
    }

    private boolean redeem(ItemStack stack, LivingEntity user, int requested) {
        if (!(user instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive() || !stack.is(this)) {
            return false;
        }
        var config = Skillcraft.config();
        int level = config.dustRedeemExperienceMultiplier() ? Skillcraft.state(player).active(Skill.EXPERIENCE) : 0;
        long perItem = (long) config.dustPrice() << level;
        int balance = Experience.balance(player);
        int count = perItem == 0 ? requested
            : (int) Math.min(requested, (Integer.MAX_VALUE - balance) / perItem);
        if (count == 0) return false;
        int gain = (int) (count * perItem);
        stack.shrink(count);
        if (gain > 0) {
            Experience.setBalance(player, balance + gain);
            player.increaseScore(gain);
        }
        Skillcraft.sync(player);
        return true;
    }
}
