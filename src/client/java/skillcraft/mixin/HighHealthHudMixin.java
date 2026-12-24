package skillcraft.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.SkillAttributes;

@Mixin(Hud.class)
abstract class HighHealthHudMixin {
    @ModifyVariable(method = "extractPlayerHealth", at = @At(value = "STORE"), index = 11)
    private float skillcraft$limitHudRows(float visibleHealth) {
        return Minecraft.getInstance().getCameraEntity() instanceof Player player && skillcraft$compact(player)
            ? 20f : visibleHealth;
    }

    @Inject(method = "extractHearts", at = @At("HEAD"), cancellable = true)
    private void skillcraft$healthBar(GuiGraphicsExtractor graphics, Player player, int x, int y,
                                      int rowHeight, int heartOffset, float max, int current, int old,
                                      int absorption, boolean blink, CallbackInfo ci) {
        if (!skillcraft$compact(player)) return;
        int filled = Math.round(80 * Math.clamp(player.getHealth() / player.getMaxHealth(), 0f, 1f));
        graphics.fill(x, y + 5, x + 81, y + 9, 0xFF452934);
        graphics.fill(x, y + 5, x + filled, y + 9, 0xFFE26778);
        String label = current + "/" + Math.round(player.getMaxHealth());
        if (absorption > 0) label += " +" + absorption;
        graphics.text(Minecraft.getInstance().font, label, x, y - 4, 0xFFFFFFFF);
        ci.cancel();
    }

    @Unique
    private static boolean skillcraft$compact(Player player) {
        var max = player.getAttribute(Attributes.MAX_HEALTH);
        return player.getMaxHealth() > 40 && max != null && max.hasModifier(SkillAttributes.HEALTH);
    }
}
