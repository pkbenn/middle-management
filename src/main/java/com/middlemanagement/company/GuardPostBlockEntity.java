package com.middlemanagement.company;

import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.util.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.UUID;

/**
 * Guard Post: up to 3 contracted company guards stand watch around it and defend whoever placed it. Upkeep is 1 Goop
 * per guard per Minecraft day from its tank; with an empty tank the guards go off duty (leave) until it's refilled.
 */
public class GuardPostBlockEntity extends BlockEntity implements GoopFuel.Tank {
    public static final int MAX_GUARDS = 3;
    public static final int TANK = 64;
    public static final int RADIUS = 24;

    private UUID owner;
    private String ownerName = "";
    private int contracts;
    private int goop;
    private long paidDay = -1;
    public final GoopFuel.Input input = new GoopFuel.Input(this);

    public GuardPostBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUARD_POST.get(), pos, state);
    }

    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    public boolean isOwner(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    public String ownerName() {
        return ownerName;
    }

    public int contracts() {
        return contracts;
    }

    public int goop() {
        return goop;
    }

    public boolean addContract() {
        if (contracts >= MAX_GUARDS) return false;
        contracts++;
        setChanged();
        return true;
    }

    @Override
    public int room() {
        return TANK - goop;
    }

    @Override
    public void add(int amount) {
        goop = Math.min(TANK, goop + amount);
        setChanged();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server) || server.getGameTime() % 100 != 0) return;
        long day = Days.gameDay(server.getServer());
        if (paidDay < 0) paidDay = day;
        if (day > paidDay) {
            // Pay each day that passed; whatever can't be paid sends the guards home.
            long owed = (day - paidDay) * contracts;
            goop = (int) Math.max(0, goop - owed);
            paidDay = day;
            setChanged();
        }
        List<GuardEntity> guards = GuardService.postGuards(server, worldPosition, RADIUS);
        boolean onDuty = goop > 0 && owner != null;
        if (!onDuty) {
            guards.forEach(GuardEntity::discard);
            return;
        }
        for (int i = guards.size(); i < contracts; i++) {
            BlockPos at = server.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    worldPosition.offset(server.random.nextInt(5) - 2, 0, server.random.nextInt(5) - 2));
            GuardService.spawnPostGuard(server, at, worldPosition, RADIUS, owner);
        }
        for (int i = contracts; i < guards.size(); i++) guards.get(i).discard();
    }

    /** Sends every guard of this post home (the post was removed). */
    public void dismiss() {
        if (level instanceof ServerLevel server) GuardService.postGuards(server, worldPosition, RADIUS).forEach(GuardEntity::discard);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        tag.putInt("contracts", contracts);
        tag.putInt("goop", goop);
        tag.putLong("paidDay", paidDay);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        contracts = tag.getInt("contracts");
        goop = tag.getInt("goop");
        paidDay = tag.contains("paidDay") ? tag.getLong("paidDay") : -1;
    }
}
