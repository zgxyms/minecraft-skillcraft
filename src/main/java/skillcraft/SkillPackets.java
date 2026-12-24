package skillcraft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class SkillPackets {
    private SkillPackets() {}

    public record Action(int skill, int operation) implements CustomPacketPayload {
        public static final int RESTORE_HEALTH = 10;
        public static final int TELEPORT = 11;
        public static final int FLIGHT_BOOST = 12;
        public static final int MINING_MODE = 13;
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "action_v14"));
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
        public static final Type<Target> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "target_level_v14"));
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

    public record Snapshot(int experience, int multiplier, int[] levels, boolean[] enabled,
                           int[] maxima, int[] multipliers, boolean[] locked, int immunities, int immunityLocks,
                           boolean freeEligible, boolean freeActive, int dustLocks, int dustPrice,
                           double strengthPerLevel, double damageBase, double projectilePerLevel, double healthPerLevel,
                           int revivalResistanceLevel, int revivalResistanceSeconds, int healPrice,
                           double lifeBase, long[] nextPrices, int experienceGainPoints, double damageReductionFactor, double cooldownFactor,
                           int experienceGainInterval, int repairInterval, long lifeBufferCooldown) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "snapshot_v14"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
            (buffer, snapshot) -> {
                buffer.writeVarInt(snapshot.experience);
                buffer.writeVarInt(snapshot.multiplier);
                buffer.writeVarInt(snapshot.immunities);
                buffer.writeVarInt(snapshot.immunityLocks);
                buffer.writeBoolean(snapshot.freeEligible);
                buffer.writeBoolean(snapshot.freeActive);
                buffer.writeVarInt(snapshot.dustLocks);
                buffer.writeVarInt(snapshot.dustPrice);
                buffer.writeDouble(snapshot.strengthPerLevel);
                buffer.writeDouble(snapshot.damageBase);
                buffer.writeDouble(snapshot.projectilePerLevel);
                buffer.writeDouble(snapshot.healthPerLevel);
                buffer.writeVarInt(snapshot.revivalResistanceLevel);
                buffer.writeVarInt(snapshot.revivalResistanceSeconds);
                buffer.writeVarInt(snapshot.healPrice);
                buffer.writeDouble(snapshot.lifeBase);
                buffer.writeVarInt(snapshot.experienceGainPoints);
                buffer.writeDouble(snapshot.damageReductionFactor);
                buffer.writeDouble(snapshot.cooldownFactor);
                buffer.writeVarInt(snapshot.experienceGainInterval);
                buffer.writeVarInt(snapshot.repairInterval);
                buffer.writeVarLong(snapshot.lifeBufferCooldown);
                for (Skill skill : Skill.values()) {
                    int index = skill.ordinal();
                    buffer.writeVarInt(snapshot.levels[index]);
                    buffer.writeBoolean(snapshot.enabled[index]);
                    buffer.writeVarInt(snapshot.maxima[index]);
                    buffer.writeVarInt(snapshot.multipliers[index]);
                    buffer.writeBoolean(snapshot.locked[index]);
                    buffer.writeVarLong(snapshot.nextPrices[index]);
                }
            },
            buffer -> {
                int experience = buffer.readVarInt();
                int multiplier = buffer.readVarInt();
                int immunities = buffer.readVarInt();
                int immunityLocks = buffer.readVarInt();
                boolean freeEligible = buffer.readBoolean();
                boolean freeActive = buffer.readBoolean();
                int dustLocks = buffer.readVarInt();
                int dustPrice = buffer.readVarInt();
                double strength = buffer.readDouble();
                double damage = buffer.readDouble();
                double projectile = buffer.readDouble();
                double health = buffer.readDouble();
                int reviveLevel = buffer.readVarInt();
                int reviveSeconds = buffer.readVarInt();
                int healPrice = buffer.readVarInt();
                double lifeBase = buffer.readDouble();
                int experienceGainPoints = buffer.readVarInt();
                double damageReductionFactor = buffer.readDouble();
                double cooldownFactor = buffer.readDouble();
                int experienceGainInterval = buffer.readVarInt();
                int repairInterval = buffer.readVarInt();
                long lifeBufferCooldown = buffer.readVarLong();
                int[] levels = new int[Skill.values().length];
                boolean[] enabled = new boolean[levels.length];
                int[] maxima = new int[levels.length];
                int[] multipliers = new int[levels.length];
                boolean[] locked = new boolean[levels.length];
                long[] nextPrices = new long[levels.length];
                for (Skill skill : Skill.values()) {
                    int index = skill.ordinal();
                    levels[index] = buffer.readVarInt();
                    enabled[index] = buffer.readBoolean();
                    maxima[index] = buffer.readVarInt();
                    multipliers[index] = buffer.readVarInt();
                    locked[index] = buffer.readBoolean();
                    nextPrices[index] = buffer.readVarLong();
                }
                return new Snapshot(experience, multiplier, levels, enabled, maxima, multipliers, locked,
                    immunities, immunityLocks, freeEligible, freeActive, dustLocks, dustPrice,
                    strength, damage, projectile, health, reviveLevel, reviveSeconds, healPrice, lifeBase, nextPrices, experienceGainPoints, damageReductionFactor,
                    cooldownFactor, experienceGainInterval, repairInterval, lifeBufferCooldown);
            });

        @Override
        public Type<Snapshot> type() {
            return TYPE;
        }
    }
}
