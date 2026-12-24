package skillcraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class DropMultiplier {
    private DropMultiplier() {}

    public static ItemEntity throwItem(Player player, ItemStack stack, boolean randomDirection, boolean keepThrower) {
        ItemEntity original = player.drop(stack, randomDirection, keepThrower);
        if (original != null && player instanceof ServerPlayer serverPlayer && player.isAlive() && !player.isSpectator()) {
            SkillState state = Skillcraft.state(serverPlayer);
            int level = state.active(Skill.DROP_MULTIPLIER);
            if (level > 0 && !original.getItem().isEmpty()) {
                ItemStack item = original.getItem();
                BigInteger count = BigInteger.valueOf(item.getCount());
                state.multipliedDrops.batches.addLast(new Batch(item.copyWithCount(1),
                    count.shiftLeft(level).subtract(count), serverPlayer.level().dimension(),
                    original.position(), original.getDeltaMovement()));
            }
        }
        return original;
    }

    private record Batch(ItemStack item, BigInteger remaining, ResourceKey<Level> dimension, Vec3 position, Vec3 velocity) {
        private static final Codec<List<Batch>> CODEC = RecordCodecBuilder.<Batch>create(builder -> builder.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Batch::item),
            Codec.STRING.xmap(value -> new BigInteger(value, 16), value -> value.toString(16))
                .fieldOf("remaining").forGetter(Batch::remaining),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Batch::dimension),
            Vec3.CODEC.fieldOf("position").forGetter(Batch::position),
            Vec3.CODEC.fieldOf("velocity").forGetter(Batch::velocity)
        ).apply(builder, Batch::new)).listOf();
    }

    static final class Queue {
        private final ArrayDeque<Batch> batches = new ArrayDeque<>();

        void tick(ServerPlayer player) {
            int budget = 128;
            var iterator = batches.iterator();
            while (iterator.hasNext() && budget > 0) {
                Batch batch = iterator.next();
                var world = player.level().getServer().getLevel(batch.dimension);
                if (world == null || world.getChunkSource().getChunkNow(
                        SectionPos.posToSectionCoord(batch.position.x), SectionPos.posToSectionCoord(batch.position.z)) == null) continue;
                BigInteger remaining = batch.remaining;
                var maxStack = BigInteger.valueOf(batch.item.getMaxStackSize());
                while (remaining.signum() > 0 && budget > 0) {
                    int size = remaining.min(maxStack).intValueExact();
                    var item = new ItemEntity(world, batch.position.x, batch.position.y, batch.position.z,
                        batch.item.copyWithCount(size), batch.velocity.x, batch.velocity.y, batch.velocity.z);
                    item.setPickUpDelay(40);
                    item.setThrower(player);
                    if (!world.addFreshEntity(item)) break;
                    remaining = remaining.subtract(BigInteger.valueOf(size));
                    budget--;
                }
                iterator.remove();
                if (remaining.signum() > 0) {
                    batches.addFirst(new Batch(batch.item, remaining, batch.dimension, batch.position, batch.velocity));
                    return;
                }
            }
        }

        void save(ValueOutput data) {
            if (!batches.isEmpty()) data.store("multiplied_drops", Batch.CODEC, List.copyOf(batches));
        }

        void load(ValueInput data) {
            batches.clear();
            data.read("multiplied_drops", Batch.CODEC).ifPresent(batches::addAll);
        }

        void copyFrom(Queue old) {
            batches.clear();
            batches.addAll(old.batches);
        }
    }
}
