package dev.meiwaku.props;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.props.block.BananaPeelBlock;
import dev.meiwaku.props.block.CashRegisterBlock;
import dev.meiwaku.props.block.ColaBottleBlock;
import dev.meiwaku.props.block.CopyMachineBlock;
import dev.meiwaku.props.block.FurnitureBlock;
import dev.meiwaku.props.block.ProductShelfBlock;
import dev.meiwaku.props.block.ToySpiderBlock;
import dev.meiwaku.props.block.WhoopeeCushionBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** props のブロック（CONTRACT の ID）。形は facing=north 基準（座る人・正面が北、背もたれが南）。 */
public final class ModBlocks {
	public static final Block PRODUCT_SHELF = reg("product_shelf", ProductShelfBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.WOOD).noOcclusion());
	public static final Block CHAIR = reg("chair", p -> new FurnitureBlock(p,
		or(Block.box(2, 0, 2, 14, 9, 14), Block.box(2, 9, 12, 14, 16, 14)), 0.5625),
		wood());
	public static final Block OFFICE_CHAIR = reg("office_chair", p -> new FurnitureBlock(p,
		or(Block.box(2, 0, 2, 14, 8, 14), Block.box(3, 8, 12, 13, 16, 14)), 0.5),
		BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion());
	public static final Block SOFA = reg("sofa", p -> new FurnitureBlock(p,
		or(Block.box(0, 0, 1, 16, 8, 16), Block.box(0, 8, 12, 16, 16, 16)), 0.5),
		BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion());
	public static final Block SCHOOL_CHAIR = reg("school_chair", p -> new FurnitureBlock(p,
		or(Block.box(3, 0, 3, 13, 8, 13), Block.box(3, 8, 11, 13, 14, 13)), 0.5),
		BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.METAL).noOcclusion());
	public static final Block OFFICE_DESK = reg("office_desk", p -> new FurnitureBlock(p,
		or(Block.box(0, 13, 0, 16, 16, 16), Block.box(1, 0, 1, 3, 13, 3), Block.box(13, 0, 1, 15, 13, 3),
			Block.box(1, 0, 13, 3, 13, 15), Block.box(13, 0, 13, 15, 13, 15), Block.box(1, 5, 12, 15, 13, 13)), -1.0),
		wood());
	public static final Block TEACHER_DESK = reg("teacher_desk", p -> new FurnitureBlock(p,
		or(Block.box(0, 12, 0, 16, 16, 16), Block.box(1, 0, 2, 5, 12, 14), Block.box(11, 0, 2, 15, 12, 14),
			Block.box(5, 2, 12, 11, 12, 14)), -1.0),
		wood());
	public static final Block CASH_REGISTER = reg("cash_register", CashRegisterBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion());
	public static final Block COPY_MACHINE = reg("copy_machine", CopyMachineBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion());
	public static final Block COLA_BOTTLE = reg("cola_bottle", ColaBottleBlock::new,
		BlockBehaviour.Properties.of().strength(0.3F).sound(SoundType.GLASS).noOcclusion());
	public static final Block WHOOPEE_CUSHION = reg("whoopee_cushion", WhoopeeCushionBlock::new,
		BlockBehaviour.Properties.of().strength(0.2F).sound(SoundType.WOOL).noOcclusion());
	public static final Block BANANA_PEEL = reg("banana_peel", BananaPeelBlock::new,
		BlockBehaviour.Properties.of().instabreak().sound(SoundType.SLIME_BLOCK).noCollision().noOcclusion());
	public static final Block TOY_SPIDER = reg("toy_spider", ToySpiderBlock::new,
		BlockBehaviour.Properties.of().instabreak().sound(SoundType.WOOL).noCollision().noOcclusion());

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.WOOD).noOcclusion();
	}

	private static VoxelShape or(VoxelShape first, VoxelShape... rest) {
		return Shapes.or(first, rest);
	}

	private static Block reg(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ModBlocks() {}
}
