package com.incendiumfinder;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;

/**
 * A vanilla "/locate structure" parancs mögötti algoritmust hívja meg,
 * de csak akkor tud érdemben dolgozni, ha a kliens ugyanabban a JVM-ben fut,
 * mint az integrált (singleplayer) szerver - mert csak ott van hozzáférés
 * a világ seedjéhez és a struktúra-elhelyezési szabályokhoz.
 *
 * Idegen (nem host) multiplayer szerveren ez a keresés nem fog találatot adni,
 * mert a kliens nem ismeri a szerver seedjét.
 */
public class StructureLocator {

	private final String targetNamespace;
	private volatile Result lastResult;

	public StructureLocator(String targetNamespace) {
		this.targetNamespace = targetNamespace;
	}

	public Result getLastResult() {
		return lastResult;
	}

	public void refresh(MinecraftClient client) {
		MinecraftServer server = client.getServer();
		if (server == null || client.player == null || client.world == null) {
			// Nem singleplayer / nincs integrált szerver -> nem tudunk pontosan keresni.
			lastResult = null;
			return;
		}

		ServerWorld serverWorld = server.getWorld(client.world.getRegistryKey());
		if (serverWorld == null) {
			lastResult = null;
			return;
		}

		Registry<Structure> structureRegistry = serverWorld.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);

		List<RegistryEntry<Structure>> matches = new ArrayList<>();
		structureRegistry.getEntrySet().forEach(entry -> {
			if (entry.getKey().getValue().getNamespace().equals(targetNamespace)) {
				matches.add(entry.getValue());
			}
		});

		if (matches.isEmpty()) {
			// Nincs betöltve Incendium struktúra-regisztráció (a mod valószínűleg nincs telepítve).
			lastResult = null;
			return;
		}

		RegistryEntryList<Structure> entryList = RegistryEntryList.of(matches);
		BlockPos playerPos = client.player.getBlockPos();
		ChunkGenerator chunkGenerator = serverWorld.getChunkManager().getChunkGenerator();

		// searchRadius chunk-ban, skipExistingChunks=false -> már meglévő struktúrát is megtalál.
		Pair<BlockPos, RegistryEntry<Structure>> located =
				chunkGenerator.locateStructure(serverWorld, entryList, playerPos, 100, false);

		if (located == null) {
			lastResult = null;
			return;
		}

		BlockPos structurePos = located.getFirst();
		String structureId = structureRegistry.getId(located.getSecond().value()).toString();

		Box boundingBox = null;
		StructureStart start = serverWorld.getStructureAccessor().getStructureAt(structurePos, located.getSecond().value());
		if (start != null && start.hasChildren()) {
			boundingBox = new Box(
					start.getBoundingBox().getMinX(), start.getBoundingBox().getMinY(), start.getBoundingBox().getMinZ(),
					start.getBoundingBox().getMaxX() + 1, start.getBoundingBox().getMaxY() + 1, start.getBoundingBox().getMaxZ() + 1
			);
		}

		lastResult = new Result(structureId, structurePos, boundingBox);
	}

	public record Result(String structureId, BlockPos pos, Box boundingBox) {
	}
}
