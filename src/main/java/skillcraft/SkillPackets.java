package skillcraft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class SkillPackets {
    private SkillPackets() {}

    public record Action(int skill, int operation) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "action_v6"));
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
        public static final Type<Target> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "target_level_v6"));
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

    public record FreeUpgradeConfirmation(String phrase) implements CustomPacketPayload {
        public static final Type<FreeUpgradeConfirmation> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "free_upgrade_confirmation"));
        public static final StreamCodec<FriendlyByteBuf, FreeUpgradeConfirmation> CODEC = StreamCodec.of(
            (buffer, confirmation) -> buffer.writeUtf(confirmation.phrase, 32),
            buffer -> new FreeUpgradeConfirmation(buffer.readUtf(32)));

        @Override
        public Type<FreeUpgradeConfirmation> type() {
            return TYPE;
        }
    }

    public record EraseTarget(boolean block, long target) implements CustomPacketPayload {
        public static final Type<EraseTarget> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "erase_target"));
        public static final StreamCodec<FriendlyByteBuf, EraseTarget> CODEC = StreamCodec.of(
            (buffer, request) -> {
                buffer.writeBoolean(request.block);
                buffer.writeLong(request.target);
            },
            buffer -> new EraseTarget(buffer.readBoolean(), buffer.readLong()));

        @Override
        public Type<EraseTarget> type() {
            return TYPE;
        }
    }

    public record Snapshot(int experience, int multiplier, int[] levels, boolean[] enabled, int immunities,
                           boolean freeEligible, boolean freeActive)
            implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "snapshot_v6"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
            (buffer, snapshot) -> {
                buffer.writeVarInt(snapshot.experience);
                buffer.writeVarInt(snapshot.multiplier);
                buffer.writeVarInt(snapshot.immunities);
                buffer.writeBoolean(snapshot.freeEligible);
                buffer.writeBoolean(snapshot.freeActive);
                for (Skill skill : Skill.values()) {
                    buffer.writeVarInt(snapshot.levels[skill.ordinal()]);
                    buffer.writeBoolean(snapshot.enabled[skill.ordinal()]);
                }
            },
            buffer -> {
                int experience = buffer.readVarInt();
                int multiplier = buffer.readVarInt();
                int immunities = buffer.readVarInt();
                boolean freeEligible = buffer.readBoolean();
                boolean freeActive = buffer.readBoolean();
                int[] levels = new int[Skill.values().length];
                boolean[] enabled = new boolean[levels.length];
                for (Skill skill : Skill.values()) {
                    levels[skill.ordinal()] = buffer.readVarInt();
                    enabled[skill.ordinal()] = buffer.readBoolean();
                }
                return new Snapshot(experience, multiplier, levels, enabled, immunities, freeEligible, freeActive);
            });

        @Override
        public Type<Snapshot> type() {
            return TYPE;
        }
    }
}








