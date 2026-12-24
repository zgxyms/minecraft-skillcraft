package skillcraft.mixin;

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface RopeTransformAccessor {
    @Invoker("setTransformation")
    void skillcraft$apply(com.mojang.math.Transformation value);
}
