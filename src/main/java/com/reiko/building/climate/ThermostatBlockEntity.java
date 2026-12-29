package com.reiko.building.climate;

import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.item.LayerItem;
import com.reiko.building.registry.ModBlockEntities;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Keeps track of the temperature in the space around a thermostat, and calls for warm or cool air. All temperatures are
 * in degrees Fahrenheit, also while it shows Celsius.
 */
public class ThermostatBlockEntity extends BlockEntity {
    public enum Mode implements StringRepresentable {
        AUTO, HEAT, COOL, OFF;

        private Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        private static Mode byName(String name) {
            for (Mode mode : values()) {
                if (mode.getSerializedName().equals(name)) {
                    return mode;
                }
            }
            return AUTO;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int SECOND = 20;
    /** How long it takes until it measures the room again. */
    private static final int REST_TICKS = 160;

    private static final double LOWEST = 45;
    private static final double HIGHEST = 90;
    private static final double COMFORTABLE = 70;
    private static final double FREEZING = 32;
    /** It calls for air when the room is this far from the setting, and lets go when it is almost there. */
    private static final double TOO_FAR = 1;
    private static final double NEAR_ENOUGH = 0.2;
    /** Before it goes over from heating to cooling or back by itself, so that the two do not take turns. */
    private static final double FAR_TOO_FAR = 3;

    /** What comes out of the vents, and how much of it in a second, in blocks of air. */
    private static final double WARM_AIR = 120;
    private static final double COOL_AIR = 52;
    private static final double FLOW = 0.7;
    /** One furnace has enough for this many open vents. With more, each gets less. */
    public static final int VENTS_PER_FURNACE = 12;
    private static final double FIRE = 45;
    /** How much heat a room with a loss of 1 loses in a second for each degree. */
    private static final double LEAKAGE = 0.035;
    /** Walls and furniture hold heat too, so a closet does not change its temperature at once. */
    private static final int LEAST_SIZE = 60;

    private double target = COMFORTABLE;
    private double temperature = Double.NaN;
    private double outdoors;
    private Mode mode = Mode.AUTO;
    private Air calling = Air.STILL;
    /** What it called for the last time that it did. */
    private Air last = Air.STILL;
    private boolean celsius;

    @Nullable
    private RoomScan scan;
    private int rest;
    @Nullable
    private RoomScan.Room room;
    /** The furnaces behind the vents of the room, and how much of its share each vent gets. */
    private Set<BlockPos> furnaces = Set.of();
    private Map<AirDucts.Vent, Double> shares = Map.of();

    public ThermostatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THERMOSTAT.get(), pos, state);
    }

    // ---------------------------------------------------------------- once a second

    public static void tick(Level level, BlockPos pos, BlockState state, ThermostatBlockEntity thermostat) {
        thermostat.measureRoom((ServerLevel) level);
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), SECOND) == 0) {
            thermostat.everySecond((ServerLevel) level);
        }
    }

    private void measureRoom(ServerLevel level) {
        if (scan == null) {
            if (rest-- > 0) {
                return;
            }
            scan = new RoomScan(level, worldPosition);
        }
        RoomScan.Room found = scan.advance();
        if (found != null) {
            room = found;
            scan = null;
            rest = REST_TICKS;
            findFurnaces(level);
        }
    }

    private void findFurnaces(ServerLevel level) {
        Set<BlockPos> found = new LinkedHashSet<>();
        Map<AirDucts.Vent, Double> split = new HashMap<>();
        for (AirDucts.Vent vent : room.vents()) {
            if (split.containsKey(vent)) {
                continue;
            }
            AirDucts.Network network = AirDucts.survey(level, vent.pos());
            long open = network.vents().stream().filter(other -> other.isOpen(level)).count();
            double share = Math.min(1, (double) VENTS_PER_FURNACE * network.furnaces().size() / Math.max(1, open));
            network.vents().forEach(other -> split.put(other, share));
            found.addAll(network.furnaces());
        }
        furnaces = found;
        shares = split;
    }

    private void everySecond(ServerLevel level) {
        Shown before = shown();
        outdoors = Weather.at(level, worldPosition);
        if (Double.isNaN(temperature)) {
            // Nobody has heated here before.
            temperature = outdoors;
        }
        if (room != null) {
            changeTemperature(level);
            decide();
            for (BlockPos pos : furnaces) {
                CentralFurnaceBlockEntity furnace = furnaceAt(level, pos);
                if (furnace != null) {
                    furnace.call(calling);
                }
            }
        }
        // Saved with the number on the screen, so that a chunk is not written again and again for nothing.
        if (!shown().equals(before)) {
            level.blockEntityChanged(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    private static CentralFurnaceBlockEntity furnaceAt(ServerLevel level, BlockPos pos) {
        return AirDucts.isLoaded(level, pos) && level.getBlockEntity(pos) instanceof CentralFurnaceBlockEntity furnace ? furnace : null;
    }

    /** Worked out from the temperature at the end of the second, which cannot shoot past what the air brings in, however small the room. */
    private void changeTemperature(ServerLevel level) {
        double weight = Math.max(LEAST_SIZE, room.size());
        double heat = weight * temperature;
        double leakage = LEAKAGE * room.loss();
        heat += leakage * outdoors;
        weight += leakage;
        for (AirDucts.Vent vent : room.vents()) {
            Air air = AirDucts.isLoaded(level, vent.pos()) && vent.isOpen(level) ? vent.air(level) : Air.STILL;
            if (air.moves()) {
                double flow = FLOW * shares.getOrDefault(vent, 0.0);
                heat += flow * (air == Air.WARM ? WARM_AIR : COOL_AIR);
                weight += flow;
            }
        }
        for (BlockPos pos : room.fires()) {
            if (AirDucts.isLoaded(level, pos) && level.getBlockState(pos).getBlock() instanceof FireplaceBlock && level.getBlockState(pos).getValue(FireplaceBlock.LIT)) {
                heat += FIRE;
            }
        }
        temperature = heat / weight;
    }

    private void decide() {
        boolean heats = mode == Mode.HEAT || mode == Mode.AUTO;
        boolean cools = mode == Mode.COOL || mode == Mode.AUTO;
        if (heats && temperature < target - tolerance(Air.WARM)) {
            calling = Air.WARM;
        } else if (cools && temperature > target + tolerance(Air.COOL)) {
            calling = Air.COOL;
        } else {
            calling = Air.STILL;
        }
        last = calling.moves() ? calling : last;
    }

    /** How far off the temperature may be before it calls for that air, or goes on calling for it. */
    private double tolerance(Air air) {
        if (calling == air) {
            return NEAR_ENOUGH;
        }
        return mode == Mode.AUTO && last.moves() && last != air ? FAR_TOO_FAR : TOO_FAR;
    }

    // ---------------------------------------------------------------- use

    /** Sets it a degree warmer or cooler, in the degrees that it shows. */
    public void turn(int degrees) {
        double now = celsius ? toCelsius(target) : target;
        double wanted = Math.round(now) + degrees;
        target = Mth.clamp(celsius ? wanted * 9 / 5 + 32 : wanted, LOWEST, HIGHEST);
        settingChanged();
    }

    public void nextMode() {
        mode = mode.next();
        settingChanged();
    }

    public void switchUnit() {
        celsius = !celsius;
        settingChanged();
    }

    /** Reacts at once, and not only a second later. */
    private void settingChanged() {
        if (room != null) {
            decide();
        }
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** What it is set to and what it does about it, or what keeps it from that. */
    public Component report() {
        MutableComponent text = LayerItem.message("thermostat_" + mode.getSerializedName(), degrees(target)).copy();
        if (room == null || Double.isNaN(temperature)) {
            return text.append(". ").append(LayerItem.message("thermostat_measuring"));
        }
        text.append(". ").append(LayerItem.message("thermostat_now", degrees(temperature), degrees(outdoors)));
        String problem = mode == Mode.OFF ? null : problem();
        if (problem != null) {
            return text.append(". ").append(LayerItem.message(problem).copy().withStyle(ChatFormatting.GOLD));
        }
        return calling.moves() ? text.append(". ").append(LayerItem.message(calling == Air.WARM ? "thermostat_heating" : "thermostat_cooling")) : text;
    }

    /** The first thing that is missing between here and the furnace, as the name of a message. */
    @Nullable
    private String problem() {
        if (room.vents().isEmpty()) {
            return "thermostat_without_vents";
        }
        if (furnaces.isEmpty()) {
            return "vents_without_furnace";
        }
        List<CentralFurnaceBlockEntity> loaded = furnaces.stream().map(pos -> furnaceAt((ServerLevel) level, pos)).filter(furnace -> furnace != null).toList();
        if (loaded.stream().noneMatch(CentralFurnaceBlockEntity::isPowered)) {
            return "furnace_without_power";
        }
        if (room.vents().stream().noneMatch(vent -> vent.isOpen(level))) {
            return "vents_shut";
        }
        if (mode == Mode.COOL || calling == Air.COOL) {
            AirConditionerBlockEntity conditioner = loaded.getFirst().conditioner();
            return conditioner == null ? "no_conditioner" : conditioner.problem();
        }
        return null;
    }

    /** For the inspection meter: how large the space is that it takes care of, and how well that keeps its heat. */
    public Component inspect() {
        if (room == null) {
            return LayerItem.message("thermostat_measuring");
        }
        long open = room.vents().stream().filter(vent -> vent.isOpen(level)).count();
        MutableComponent text = LayerItem.message("room", room.size(), open, room.vents().size()).copy();
        if (room.cutOff()) {
            text.append(" | ").append(LayerItem.message("room_endless"));
        } else if (room.openings() > 0) {
            text.append(" | ").append(LayerItem.message("room_openings", room.openings()));
        }
        // With this much of a difference to the outdoors, one open vent just keeps up.
        double perVent = FLOW * (WARM_AIR - COMFORTABLE) / (LEAKAGE * Math.max(room.loss(), 0.01));
        return text.append(" | ").append(LayerItem.message("room_needs", Mth.ceil((COMFORTABLE - FREEZING) / perVent)));
    }

    // ---------------------------------------------------------------- what it shows

    /** All that can be seen of it. */
    private record Shown(int inside, int target, Mode mode, Air calling, boolean celsius) {
    }

    private Shown shown() {
        return new Shown(rounded(temperature), rounded(target), mode, calling, celsius);
    }

    private static double toCelsius(double degrees) {
        return (degrees - 32) * 5 / 9;
    }

    private int rounded(double degrees) {
        return (int) Math.round(celsius ? toCelsius(degrees) : degrees);
    }

    private String degrees(double degrees) {
        return rounded(degrees) + (celsius ? " °C" : " °F");
    }

    /** Whether it has measured anything yet. */
    public boolean isReady() {
        return !Double.isNaN(temperature);
    }

    /** In the degrees that it shows. */
    public int shownTemperature() {
        return rounded(temperature);
    }

    public int shownTarget() {
        return rounded(target);
    }

    public Mode mode() {
        return mode;
    }

    public Air calling() {
        return calling;
    }

    public double temperature() {
        return temperature;
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("target", target);
        if (isReady()) {
            tag.putDouble("temperature", temperature);
        }
        tag.putString("mode", mode.getSerializedName());
        tag.putString("calling", calling.getSerializedName());
        tag.putString("last", last.getSerializedName());
        tag.putBoolean("celsius", celsius);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = tag.contains("target") ? Mth.clamp(tag.getDouble("target"), LOWEST, HIGHEST) : COMFORTABLE;
        temperature = tag.contains("temperature") ? tag.getDouble("temperature") : Double.NaN;
        mode = Mode.byName(tag.getString("mode"));
        calling = Air.byName(tag.getString("calling"));
        last = Air.byName(tag.getString("last"));
        celsius = tag.getBoolean("celsius");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
