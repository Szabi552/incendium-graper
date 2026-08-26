package com.incendiumfinder;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StructureLocator {

	private final String targetNamespace;

	private static final Pattern COORD_PATTERN =
			Pattern.compile("[\\[(]\\s*(-?\\d+)\\s*,\\s*(?:~|-?\\d+)\\s*,\\s*(-?\\d+)\\s*[\\])]");

	private final Deque<Identifier> queue = new ArrayDeque<>();
	private Identifier awaiting;
	private int ticksSinceSent;
	private static final int RESPONSE_TIMEOUT_TICKS = 100;

	private volatile Result lastResult;
	private Result bestThisPass;

	public StructureLocator(String targetNamespace) {
		this.targetNamespace = targetNamespace;
	}

	public Result getLastResult() {
		return lastResult;
	}

	public void registerMessageListener() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (awaiting == null) {
				return;
			}
			String plain = message.getString();
			Matcher matcher = COORD_PATTERN.matcher(plain);
			if (matcher.find()) {
				int x = Integer.parseInt(matcher.group(1));
				int z = Integer.parseInt(matcher.group(2));
				MinecraftClient client = MinecraftClient.getInstance();
				BlockPos playerPos = client.player != null ? client.player.getBlockPos() : BlockPos.ORIGIN;
				BlockPos pos = new BlockPos(x, playerPos.getY(), z);

				Result candidate = new Result(awaiting.toString(), pos);
				if (bestThisPass == null || distSq(candidate.pos(), playerPos) < distSq(bestThisPass.pos(), playerPos)) {
					bestThisPass = candidate;
				}
			}
			awaiting = null;
		});
	}

	private static double distSq(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX();
		double dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}

	public void startSearch(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}
		if (!queue.isEmpty() || awaiting != null) {
			return;
		}

		Registry<net.minecraft.world.gen.structure.Structure> structureRegistry =
				client.world.getRegistryManager().get(RegistryKeys.STRUCTURE).orElse(null);

		if (structureRegistry == null) {
			lastResult = null;
			return;
		}

		List<Identifier> matches = new ArrayList<>();
		structureRegistry.getIds().forEach(id -> {
			if (id.getNamespace().equals(targetNamespace)) {
				matches.add(id);
			}
		});

		if (matches.isEmpty()) {
			lastResult = null;
			return;
		}

		bestThisPass = null;
		queue.addAll(matches);
		sendNext(client);
	}

	public void tick(MinecraftClient client) {
		if (awaiting != null) {
			ticksSinceSent++;
			if (ticksSinceSent > RESPONSE_TIMEOUT_TICKS) {
				awaiting = null;
				sendNext(client);
			}
			return;
		}
		if (!queue.isEmpty()) {
			sendNext(client);
		} else if (bestThisPass != null) {
			lastResult = bestThisPass;
			bestThisPass = null;
		}
	}

	private void sendNext(MinecraftClient client) {
		Identifier next = queue.poll();
		if (next == null) {
			return;
		}
		if (client.player == null || client.getNetworkHandler() == null) {
			queue.clear();
			return;
		}
		awaiting = next;
		ticksSinceSent = 0;
		client.getNetworkHandler().sendCommand("locate structure " + next);
	}

	public record Result(String structureId, BlockPos pos) {
	}
}
