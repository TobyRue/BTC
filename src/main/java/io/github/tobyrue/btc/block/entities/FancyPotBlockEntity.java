package io.github.tobyrue.btc.block.entities;

import io.github.tobyrue.btc.block.ModBlocks;
import io.github.tobyrue.btc.ducks.RandomFunctionRunnerAccess;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.inventory.SingleStackInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.function.CommandFunctionManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

public class FancyPotBlockEntity extends BlockEntity implements LootableInventory, SingleStackInventory.SingleStackBlockEntityInventory {

    @Unique
    private final List<Identifier> btc$functions = new ArrayList<>();
    @Unique
    private float btc$chanceToRun = 1f;

    private ItemStack stack;
    @Nullable
    protected RegistryKey<LootTable> lootTableId;
    protected long lootTableSeed;

    public FancyPotBlockEntity(BlockPos pos, BlockState state) {
        super(switch (state.getBlock()) {
            case Block block when state.isOf(ModBlocks.FANCY_RED_POT) -> ModBlockEntities.FANCY_RED_BLOCK_ENTITY;
            case Block block when state.isOf(ModBlocks.FANCY_GREEN_POT) -> ModBlockEntities.FANCY_GREEN_BLOCK_ENTITY;
            case Block block when state.isOf(ModBlocks.FANCY_BLUE_POT) -> ModBlockEntities.FANCY_BLUE_BLOCK_ENTITY;
            default -> throw new IllegalStateException("Unexpected value: " + state.getBlock());
        }, pos, state);
        this.stack = ItemStack.EMPTY;
    }

    @Unique
    public float getBtc$chanceToRun() {
        return btc$chanceToRun;
    }

    @Unique
    public List<Identifier> getBtc$functions() {
        return btc$functions;
    }

    @Unique
    public void btc$runRandomFunction(ServerWorld world) {

        Identifier selected = this.btc$functions.get(world.getRandom().nextInt(this.btc$functions.size()));
        CommandFunctionManager manager = world.getServer().getCommandFunctionManager();

        manager.getFunction(selected).ifPresent(function -> {
            ServerCommandSource source = world.getServer().getCommandSource()
                    .withWorld(world)
                    .withPosition(Vec3d.ofCenter(this.getPos()))
                    .withRotation(getRotation(Direction.UP))
                    .withLevel(2)
                    .withSilent();

            manager.execute(function, source);
        });
    }

    @Unique
    private static Vec2f getRotation(Direction facing) {
        return switch (facing) {
            case DOWN -> new Vec2f(90, 0);
            case UP -> new Vec2f(-90, 0);
            default -> new Vec2f(0, facing.asRotation());
        };
    }

    public void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.writeNbt(nbt, registryLookup);
        if (!this.writeLootTable(nbt) && !this.stack.isEmpty()) {
            nbt.put("item", this.stack.encode(registryLookup));
        }
        NbtList list = new NbtList();
        for (Identifier id : this.btc$functions) {
            list.add(NbtString.of(id.toString()));
        }
        nbt.put("Functions", list);
        nbt.putFloat("ChanceToRun", btc$chanceToRun);
    }

    public void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.readNbt(nbt, registryLookup);
        if (!this.readLootTable(nbt)) {
            if (nbt.contains("item", NbtElement.COMPOUND_TYPE)) {
                this.stack = ItemStack.fromNbt(registryLookup, nbt.getCompound("item")).orElse(ItemStack.EMPTY);
            }
        }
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
    }

    public BlockEntityUpdateS2CPacket toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registryLookup) {
        return this.createComponentlessNbt(registryLookup);
    }

    @Nullable
    public RegistryKey<LootTable> getLootTable() {
        return this.lootTableId;
    }

    @Override
    public void setLootTable(@Nullable RegistryKey<LootTable> lootTable) {
        this.lootTableId = lootTable;
    }

    @Override
    public long getLootTableSeed() {
        return this.lootTableSeed;
    }

    @Override
    public void setLootTableSeed(long lootTableSeed) {
        this.lootTableSeed = lootTableSeed;
    }

    @Override
    protected void addComponents(ComponentMap.Builder componentMapBuilder) {
        super.addComponents(componentMapBuilder);
        componentMapBuilder.add(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(this.stack)));
    }

    @Override
    protected void readComponents(BlockEntity.ComponentsAccess components) {
        super.readComponents(components);
        this.stack = components.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT).copyFirstStack();
    }

    @Override
    public void removeFromCopiedStackNbt(NbtCompound nbt) {
        super.removeFromCopiedStackNbt(nbt);
        nbt.remove("sherds");
        nbt.remove("item");
    }

    public ItemStack getStack() {
        this.generateLoot((PlayerEntity)null);
        return this.stack;
    }

    public ItemStack decreaseStack(int count) {
        this.generateLoot((PlayerEntity)null);
        ItemStack itemStack = this.stack.split(count);
        if (this.stack.isEmpty()) {
            this.stack = ItemStack.EMPTY;
        }

        return itemStack;
    }

    public void setStack(ItemStack stack) {
        this.generateLoot((PlayerEntity)null);
        this.stack = stack;
    }

    public ItemStack asStack(BlockState state) {
        ItemStack itemStack = state.getBlock().asItem().getDefaultStack();
        itemStack.applyComponentsFrom(this.createComponentMap());
        return itemStack;
    }


    @Override
    public BlockEntity asBlockEntity() {
        return this;
    }
}
