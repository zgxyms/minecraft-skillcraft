package skillcraft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class SkillPackets {
    private SkillPackets() {}

    public record Action(int skill, int operation) implements CustomPacketPayload {
        public static final int RESTORE_HEALTH = 10;
        public static final int TELEPORT = 11;
        public static final int FLIGHT_BOOST = 12;
        public static final int MINING_MODE = 13;
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "action_v19"));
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
        public static final Type<Target> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "target_level_v19"));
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

    record ToggleFeedback(String text) implements CustomPacketPayload {
        static final Type<ToggleFeedback> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "toggle_feedback"));
        static final StreamCodec<FriendlyByteBuf, ToggleFeedback> CODEC = StreamCodec.of(
            (buffer, packet) -> buffer.writeUtf(packet.text(), 80),
            buffer -> new ToggleFeedback(buffer.readUtf(80)));

        @Override
        public Type<ToggleFeedback> type() {
            return TYPE;
        }
    }

    record ImpactRules(BlockRules rules) implements CustomPacketPayload {
        static final Type<ImpactRules> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "impact_rules"));
        static final StreamCodec<FriendlyByteBuf, ImpactRules> CODEC = StreamCodec.of((buffer, packet) -> {
            buffer.writeVarInt(packet.rules.impacts().size());
            packet.rules.impacts().forEach((id, speed) -> {
                buffer.writeIdentifier(id);
                buffer.writeDouble(speed);
            });
            buffer.writeVarInt(packet.rules.bands().size());
            for (var band : packet.rules.bands()) {
                buffer.writeDouble(band.minimum());
                buffer.writeDouble(band.upper());
                buffer.writeBoolean(band.inclusive());
                buffer.writeDouble(band.speed());
            }
        }, buffer -> {
            var impacts = new java.util.HashMap<Identifier, Double>();
            int overrides = buffer.readVarInt();
            for (int i = 0; i < overrides; i++) impacts.put(buffer.readIdentifier(), buffer.readDouble());
            var bands = new java.util.ArrayList<BlockRules.Band>();
            int size = buffer.readVarInt();
            for (int i = 0; i < size; i++) {
                bands.add(new BlockRules.Band(buffer.readDouble(), buffer.readDouble(), buffer.readBoolean(), buffer.readDouble()));
            }
            return new ImpactRules(BlockRules.create(java.util.Map.of(), impacts, bands));
        });

        @Override
        public Type<ImpactRules> type() {
            return TYPE;
        }
    }

    public record RayInput(boolean held) implements CustomPacketPayload {
        public static final Type<RayInput> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "heat_ray_input"));
        public static final StreamCodec<FriendlyByteBuf, RayInput> CODEC = StreamCodec.of(
            (buffer, packet) -> buffer.writeBoolean(packet.held), buffer -> new RayInput(buffer.readBoolean()));

        @Override
        public Type<RayInput> type() {
            return TYPE;
        }
    }

    public record RayCharge(int remaining, int capacity) implements CustomPacketPayload {
        public static final Type<RayCharge> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "heat_ray_charge"));
        public static final StreamCodec<FriendlyByteBuf, RayCharge> CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeVarInt(packet.remaining);
                buffer.writeVarInt(packet.capacity);
            }, buffer -> new RayCharge(buffer.readVarInt(), buffer.readVarInt()));

        @Override
        public Type<RayCharge> type() {
            return TYPE;
        }
    }

    public record RayBeam(int shooter, Vec3 start, Vec3 end, boolean block) implements CustomPacketPayload {
        public static final Type<RayBeam> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "heat_ray_beam"));
        public static final StreamCodec<FriendlyByteBuf, RayBeam> CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeVarInt(packet.shooter);
                Vec3.STREAM_CODEC.encode(buffer, packet.start);
                Vec3.STREAM_CODEC.encode(buffer, packet.end);
                buffer.writeBoolean(packet.block);
            }, buffer -> new RayBeam(buffer.readVarInt(), Vec3.STREAM_CODEC.decode(buffer),
                Vec3.STREAM_CODEC.decode(buffer), buffer.readBoolean()));

        @Override
        public Type<RayBeam> type() {
            return TYPE;
        }
    }

    public record Snapshot(int experience, int multiplier, int[] levels, boolean[] enabled,
                           int[] maxima, int[] configuredMaxima, int[] multipliers, boolean[] locked, int immunities,
                           boolean freeEligible, boolean freeActive, int dustLocks, int dustPrice,
                           double strengthPerLevel, double damageMultiplier, double projectilePerLevel, double healthPerLevel,
                           int revivalResistanceLevel, int revivalResistanceSeconds, int healPrice,
                           double lifeMultiplier, long[] nextPrices, int experienceGainPoints, double damageReductionFactor, double cooldownFactor,
                           int experienceGainInterval, int repairInterval, long lifeBufferCooldown,
                           float heatRayDamage, int heatRayCapacity) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath("skillcraft", "snapshot_v19"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
            (buffer, snapshot) -> {
                buffer.writeVarInt(snapshot.experience);
                buffer.writeVarInt(snapshot.multiplier);
                buffer.writeVarInt(snapshot.immunities);
                buffer.writeBoolean(snapshot.freeEligible);
                buffer.writeBoolean(snapshot.freeActive);
                buffer.writeVarInt(snapshot.dustLocks);
                buffer.writeVarInt(snapshot.dustPrice);
                buffer.writeDouble(snapshot.strengthPerLevel);
                buffer.writeDouble(snapshot.damageMultiplier);
                buffer.writeDouble(snapshot.projectilePerLevel);
                buffer.writeDouble(snapshot.healthPerLevel);
                buffer.writeVarInt(snapshot.revivalResistanceLevel);
                buffer.writeVarInt(snapshot.revivalResistanceSeconds);
                buffer.writeVarInt(snapshot.healPrice);
                buffer.writeDouble(snapshot.lifeMultiplier);
                buffer.writeVarInt(snapshot.experienceGainPoints);
                buffer.writeDouble(snapshot.damageReductionFactor);
                buffer.writeDouble(snapshot.cooldownFactor);
                buffer.writeVarInt(snapshot.experienceGainInterval);
                buffer.writeVarInt(snapshot.repairInterval);
                buffer.writeVarLong(snapshot.lifeBufferCooldown);
                buffer.writeFloat(snapshot.heatRayDamage);
                buffer.writeVarInt(snapshot.heatRayCapacity);
                for (Skill skill : Skill.values()) {
                    int index = skill.ordinal();
                    buffer.writeVarInt(snapshot.levels[index]);
                    buffer.writeBoolean(snapshot.enabled[index]);
                    buffer.writeVarInt(snapshot.maxima[index]);
                    buffer.writeVarInt(snapshot.configuredMaxima[index]);
                    buffer.writeVarInt(snapshot.multipliers[index]);
                    buffer.writeBoolean(snapshot.locked[index]);
                    buffer.writeVarLong(snapshot.nextPrices[index]);
                }
            },
            buffer -> {
                int experience = buffer.readVarInt();
                int multiplier = buffer.readVarInt();
                int immunities = buffer.readVarInt();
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
                double lifeMultiplier = buffer.readDouble();
                int experienceGainPoints = buffer.readVarInt();
                double damageReductionFactor = buffer.readDouble();
                double cooldownFactor = buffer.readDouble();
                int experienceGainInterval = buffer.readVarInt();
                int repairInterval = buffer.readVarInt();
                long lifeBufferCooldown = buffer.readVarLong();
                float heatRayDamage = buffer.readFloat();
                int heatRayCapacity = buffer.readVarInt();
                int[] levels = new int[Skill.values().length];
                boolean[] enabled = new boolean[levels.length];
                int[] maxima = new int[levels.length];
                int[] configuredMaxima = new int[levels.length];
                int[] multipliers = new int[levels.length];
                boolean[] locked = new boolean[levels.length];
                long[] nextPrices = new long[levels.length];
                for (Skill skill : Skill.values()) {
                    int index = skill.ordinal();
                    levels[index] = buffer.readVarInt();
                    enabled[index] = buffer.readBoolean();
                    maxima[index] = buffer.readVarInt();
                    configuredMaxima[index] = buffer.readVarInt();
                    multipliers[index] = buffer.readVarInt();
                    locked[index] = buffer.readBoolean();
                    nextPrices[index] = buffer.readVarLong();
                }
                return new Snapshot(experience, multiplier, levels, enabled, maxima, configuredMaxima, multipliers, locked,
                    immunities, freeEligible, freeActive, dustLocks, dustPrice,
                    strength, damage, projectile, health, reviveLevel, reviveSeconds, healPrice, lifeMultiplier, nextPrices, experienceGainPoints, damageReductionFactor,
                    cooldownFactor, experienceGainInterval, repairInterval, lifeBufferCooldown, heatRayDamage, heatRayCapacity);
            });

        @Override
        public Type<Snapshot> type() {
            return TYPE;
        }
    }
}
