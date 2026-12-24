package skillcraft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class SkillPackets {
    private SkillPackets() {}

    public record Action(int skill, int operation) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "action_v4"));
        public static final StreamCodec<FriendlyByteBuf, Action> CODEC = StreamCodec.of(
            (buffer, action) -> {
                buffer.writeVarInt(action.skill);
                buffer.writeVarInt(action.operation);
            },
            buffer -> new Action(buffer.readVarInt(), buffer.readVarInt()));

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    public record Target(int skill, int level) implements CustomPacketPayload {
        public static final Type<Target> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "target_level_v4"));
        public static final StreamCodec<FriendlyByteBuf, Target> CODEC = StreamCodec.of(
            (buffer, target) -> {
                buffer.writeVarInt(target.skill);
                buffer.writeVarInt(target.level);
            },
            buffer -> new Target(buffer.readVarInt(), buffer.readVarInt()));

        @Override
        public Type<Target> type() {
            return TYPE;
        }
    }

    public record CopyItem(int entity, boolean offHand) implements CustomPacketPayload {
        public static final Type<CopyItem> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "copy_item"));
        public static final StreamCodec<FriendlyByteBuf, CopyItem> CODEC = StreamCodec.of(
            (buffer, request) -> {
                buffer.writeVarInt(request.entity);
                buffer.writeBoolean(request.offHand);
            },
            buffer -> new CopyItem(buffer.readVarInt(), buffer.readBoolean()));

        @Override
        public Type<CopyItem> type() {
            return TYPE;
        }
    }

    public record Snapshot(int experience, int multiplier, int[] levels, boolean[] enabled, int immunities)
            implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "snapshot_v4"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
            (buffer, snapshot) -> {
                buffer.writeVarInt(snapshot.experience);
                buffer.writeVarInt(snapshot.multiplier);
                buffer.writeVarInt(snapshot.immunities);
                for (Skill skill : Skill.values()) {
                    buffer.writeVarInt(snapshot.levels[skill.ordinal()]);
                    buffer.writeBoolean(snapshot.enabled[skill.ordinal()]);
                }
            },
            buffer -> {
                int experience = buffer.readVarInt();
                int multiplier = buffer.readVarInt();
                int immunities = buffer.readVarInt();
                int[] levels = new int[Skill.values().length];
                boolean[] enabled = new boolean[levels.length];
                for (Skill skill : Skill.values()) {
                    levels[skill.ordinal()] = buffer.readVarInt();
                    enabled[skill.ordinal()] = buffer.readBoolean();
                }
                return new Snapshot(experience, multiplier, levels, enabled, immunities);
            });

        @Override
        public Type<Snapshot> type() {
            return TYPE;
        }
    }
}





