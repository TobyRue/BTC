package io.github.tobyrue.btc.mixin;

import net.minecraft.block.BarrelBlock;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.function.CommandFunctionManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(BarrelBlockEntity.class)
public class BarrelBlockEntityMixin {
    @Unique
    private final List<Identifier> btc$functions = new ArrayList<>();
    @Unique
    private float btc$chanceToRun = 1f;
    @Unique
    private boolean btc$hasBeenOpened = false;


    @Inject(method = "onOpen", at = @At("TAIL"))
    public void onOpen(PlayerEntity player, CallbackInfo ci) {
        World world = player.getWorld();
        if (world instanceof ServerWorld serverWorld && !btc$hasBeenOpened && !this.btc$functions.isEmpty()) {
            if (serverWorld.getRandom().nextFloat() < btc$chanceToRun) {
                btc$runRandomFunction(serverWorld);
            }
            btc$hasBeenOpened = true;
            ((BarrelBlockEntity) (Object) this).markDirty();
        }
    }

    @Unique
    private void btc$runRandomFunction(ServerWorld world) {
        BarrelBlockEntity entity = (BarrelBlockEntity) (Object) this;

        Identifier selected = this.btc$functions.get(world.getRandom().nextInt(this.btc$functions.size()));
        CommandFunctionManager manager = world.getServer().getCommandFunctionManager();

        if (entity.getCachedState().contains(BarrelBlock.FACING)) {
            manager.getFunction(selected).ifPresent(function -> {
                ServerCommandSource source = world.getServer().getCommandSource()
                        .withWorld(world)
                        .withPosition(Vec3d.ofCenter(entity.getPos()))
                        .withRotation(getRotation(entity.getCachedState().get(BarrelBlock.FACING)))
                        .withLevel(2)
                        .withSilent();

                manager.execute(function, source);
            });
        }
    }

    @Unique
    private static Vec2f getRotation(Direction facing) {
        return switch (facing) {
            case DOWN -> new Vec2f(90, 0);
            case UP -> new Vec2f(-90, 0);
            default -> new Vec2f(0, facing.asRotation());
        };
    }

    @Inject(method = "readNbt", at = @At("TAIL"))
    protected void btc$readBarrelNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup, CallbackInfo ci) {
        this.btc$functions.clear();
        if (nbt.contains("Functions", NbtElement.LIST_TYPE)) {
            NbtList list = nbt.getList("Functions", NbtElement.STRING_TYPE);
            for (int i = 0; i < list.size(); i++) {
                Identifier id = Identifier.tryParse(list.getString(i));
                if (id != null) {
                    this.btc$functions.add(id);
                }
            }
        }
        if (nbt.contains("ChanceToRun")) {
            this.btc$chanceToRun = nbt.getFloat("ChanceToRun");
        }
        if (nbt.contains("HasBeenOpened")) {
            this.btc$hasBeenOpened = nbt.getBoolean("HasBeenOpened");
        }
    }

    @Inject(method = "writeNbt", at = @At("TAIL"))
    protected void btc$writeBarrelNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup, CallbackInfo ci) {
        NbtList list = new NbtList();
        for (Identifier id : this.btc$functions) {
            list.add(NbtString.of(id.toString()));
        }
        nbt.put("Functions", list);
        nbt.putFloat("ChanceToRun", btc$chanceToRun);
        nbt.putBoolean("HasBeenOpened", btc$hasBeenOpened);
    }
}
