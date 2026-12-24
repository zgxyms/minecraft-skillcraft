package skillcraft.mixin;

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.BlockDisplay.class)
public interface RopeBlockAccessor {
    @Invoker("setBlockState")
    void skillcraft$apply(net.minecraft.world.level.block.state.BlockState value);
}
