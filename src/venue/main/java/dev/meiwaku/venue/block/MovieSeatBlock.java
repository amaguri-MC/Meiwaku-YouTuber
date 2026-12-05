package dev.meiwaku.venue.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;

/** 映画館の座席。facing = 座った人が向く向き。タグ meiwaku:seats に入れると props の座席処理で座れる（agent/tasks/venue/seats_add.md）。 */
public class MovieSeatBlock extends VenueBlock {
	public MovieSeatBlock(Properties props) {
		super(props, Shapes.or(Block.box(1, 0, 1, 15, 9, 15), Block.box(1, 9, 11, 15, 17, 15)));
	}
}
