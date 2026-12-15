package dev.cjber.retrostructures;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;

/**
 * Records every structure start placed by the mod, so a second run never places
 * the same structure in the same chunk again, even if a chunk's generated data
 * was copied or restored without the start.
 */
public final class PlacedStructures extends PersistentState {
	private static final String STORAGE_KEY = "retrostructures_placed";
	private static final String LIST_KEY = "placements";

	private final Set<String> placements = new HashSet<>();

	public static PlacedStructures get(ServerWorld world) {
		return world.getPersistentStateManager().getOrCreate(PlacedStructures::fromNbt, PlacedStructures::new, STORAGE_KEY);
	}

	public static String key(ServerWorld world, Identifier structureId, int chunkX, int chunkZ) {
		return world.getRegistryKey().getValue() + "|" + structureId + "|" + chunkX + "," + chunkZ;
	}

	public boolean contains(String key) {
		return placements.contains(key);
	}

	public void record(String key) {
		if (placements.add(key)) {
			markDirty();
		}
	}

	public int size() {
		return placements.size();
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt) {
		NbtList list = new NbtList();
		for (String key : placements) {
			list.add(NbtString.of(key));
		}
		nbt.put(LIST_KEY, list);
		return nbt;
	}

	private static PlacedStructures fromNbt(NbtCompound nbt) {
		PlacedStructures state = new PlacedStructures();
		NbtList list = nbt.getList(LIST_KEY, NbtElement.STRING_TYPE);
		for (int i = 0; i < list.size(); i++) {
			state.placements.add(list.getString(i));
		}
		return state;
	}
}
