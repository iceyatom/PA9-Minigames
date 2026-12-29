package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.client.mixin.DisplayAccessor;
import com.iceyatom.pa9minigames.client.mixin.ItemDisplayAccessor;
import com.iceyatom.pa9minigames.tiktoklive.NukeTimeline;
import com.mojang.math.Transformation;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * A nuke falls on the host, seen from outside. The bomb and the camera exist only in the host's
 * client; {@link NukeBlast} does the rest. See {@link NukeTimeline} for the order of events.
 */
public final class NukeCutscene {
	/** What the camera sees. */
	public record View(Vec3 position, float yaw, float pitch) {
	}

	private static final Identifier MODEL = Identifier.fromNamespaceAndPath(PA9Minigames.MOD_ID, "nuke");
	/** The model is 3 blocks long, with its middle at the entity. */
	private static final float SCALE = 2.6F;
	private static final double HALF_LENGTH = 1.5 * SCALE;
	private static final double SPIN_DEGREES = 2.5;
	private static final double GROUND_CAMERA_DISTANCE = 16;
	/** The ground camera zooms in until the picture is this many blocks high at the bomb. */
	private static final double GROUND_VIEW_HEIGHT = 24;
	private static final double MIN_FOV = 20;
	private static final double MAX_FOV = 70;
	/** The longest the cutscene waits for a slow server, in ticks. */
	private static final int MAX_WAIT = 200;
	/** Client-only entities need an ID the server never uses. */
	private static final int ENTITY_ID = -909_000_001;

	private static NukeCutscene current;

	private final Minecraft minecraft;
	private final LocalPlayer player;
	private final ClientLevel level;
	private final IntegratedServer server;
	private final UUID host;
	private final boolean everyone;
	private final Vec3 impact;
	private final double startAngle;
	private final float playerYaw;
	private final float playerPitch;
	private Vec3 groundCamera;
	private CameraType previousCamera;
	private Display.ItemDisplay bomb;
	private int time;
	private int waited;
	/** Set by the server when it has finished with the explosion and the kill. */
	private volatile boolean exploded;
	private volatile boolean killed;

	private NukeCutscene(Minecraft minecraft, boolean everyone) {
		this.minecraft = minecraft;
		this.player = minecraft.player;
		this.level = minecraft.level;
		this.server = minecraft.getSingleplayerServer();
		this.host = player.getUUID();
		this.everyone = everyone;
		this.impact = findImpact();
		this.playerYaw = player.getYRot();
		this.playerPitch = player.getXRot();
		this.startAngle = Math.toRadians(playerYaw + 90); // the way the player looks
	}

	static void start(Minecraft minecraft, boolean everyone) {
		stop();
		NukeCutscene scene = new NukeCutscene(minecraft, everyone);
		current = scene;
		if (minecraft.gui.screen() != null && !minecraft.gui.screen().isPauseScreen()) {
			scene.player.closeContainer(); // inventory, chest or chat
			minecraft.gui.setScreen(null);
		}
		scene.server.execute(() -> NukeBlast.shield(scene.server, scene.host, everyone));
	}

	static boolean isRunning() {
		return current != null;
	}

	/** Ends the cutscene early, without the kill. Does nothing if there isn't one. */
	static void stop() {
		NukeCutscene scene = current;
		if (scene != null) {
			current = null;
			scene.leaveCinematic();
			scene.server.execute(NukeBlast::unshield);
		}
	}

	/** Before each game tick: the player can't act, so forget the keys that were pressed. */
	static void beforeTick() {
		if (current != null && current.time < NukeTimeline.KILL) {
			KeyMapping.releaseAll();
			current.player.setYRot(current.playerYaw);
			current.player.setXRot(current.playerPitch);
		}
	}

	/** After each game tick that isn't paused. */
	static void tick() {
		if (current != null) {
			current.advance();
		}
	}

	private void advance() {
		if (time < NukeTimeline.KILL && (minecraft.player != player || minecraft.level != level || !player.isAlive())) {
			stop(); // died, respawned or changed dimension some other way
			return;
		}
		if (mustWaitForServer() && waited++ < MAX_WAIT) {
			return;
		}
		time++;
		switch (time) {
			case NukeTimeline.CINEMATIC_START -> enterCinematic();
			case NukeTimeline.GROUND_SHOT -> groundCamera = findGroundCamera();
			case NukeTimeline.IMPACT -> {
				removeBomb();
				server.execute(() -> {
					NukeBlast.explode(server, host, impact);
					exploded = true;
				});
			}
			case NukeTimeline.CINEMATIC_END -> leaveCinematic();
			case NukeTimeline.KILL -> server.execute(() -> {
				NukeBlast.kill(server, host, everyone);
				killed = true;
			});
			case NukeTimeline.END -> current = null;
			default -> {
			}
		}
		if (bomb != null) {
			bomb.setPos(bombPosition(time));
			bomb.setYRot((float) (time * SPIN_DEGREES));
			trail();
		} else if (time >= NukeTimeline.IMPACT && time < NukeTimeline.CINEMATIC_END) {
			mushroomCloud(time - NukeTimeline.IMPACT);
		}
	}

	/** Whether the next part would start before the server has done its share of this one. */
	private boolean mustWaitForServer() {
		return time == NukeTimeline.IMPACT && !exploded
				|| time == NukeTimeline.END - 1 && !(killed && (minecraft.player != player || !player.isAlive()));
	}

	/** The surface above or below the player. Under a dimension's ceiling, the player's own position. */
	private Vec3 findImpact() {
		int x = player.getBlockX();
		int z = player.getBlockZ();
		int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		boolean noSurface = level.dimensionType().hasCeiling() || surface <= level.getMinY();
		return new Vec3(player.getX(), noSurface ? player.getY() : surface, player.getZ());
	}

	private void enterCinematic() {
		previousCamera = minecraft.options.getCameraType();
		// Not first person: draws the player, and hides the hand.
		minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);

		ItemStack stack = new ItemStack(Items.TNT);
		stack.set(DataComponents.ITEM_MODEL, MODEL);
		bomb = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		((ItemDisplayAccessor) bomb).pa9minigames$setItemStack(stack);
		((DisplayAccessor) bomb).pa9minigames$setTransformation(
				new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(SCALE), new Quaternionf()));
		((DisplayAccessor) bomb).pa9minigames$setViewRange(8);
		bomb.setId(ENTITY_ID);
		Vec3 position = bombPosition(time);
		bomb.snapTo(position.x, position.y, position.z, 0, 0);
		level.addEntity(bomb);
		level.playLocalSound(impact.x, impact.y + 20, impact.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 6, 0.5F, false);
	}

	private void leaveCinematic() {
		removeBomb();
		if (previousCamera != null) {
			minecraft.options.setCameraType(previousCamera);
			previousCamera = null;
		}
	}

	private void removeBomb() {
		if (bomb != null) {
			bomb.discard();
			bomb = null;
		}
	}

	private Vec3 bombPosition(double at) {
		return impact.add(0, NukeTimeline.height(at) + HALF_LENGTH, 0);
	}

	private void trail() {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 4; i++) {
			level.addAlwaysVisibleParticle(i < 2 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, true,
					bomb.getX() + random.nextGaussian() * 0.5, bomb.getY() + HALF_LENGTH + random.nextDouble(), bomb.getZ() + random.nextGaussian() * 0.5,
					0, 0.05, 0);
		}
	}

	/** A rising column of smoke with a growing cap. */
	private void mushroomCloud(int age) {
		RandomSource random = level.getRandom();
		double top = Math.min(14, 2 + age * 0.6);
		for (int i = 0; i < 14; i++) {
			boolean cap = i < 9;
			double angle = random.nextDouble() * Math.PI * 2;
			double radius = cap ? (2 + age * 0.15) * Math.sqrt(random.nextDouble()) : random.nextDouble() * 1.5;
			level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
					impact.x + Math.cos(angle) * radius, impact.y + (cap ? top + random.nextDouble() * 1.5 : random.nextDouble() * top),
					impact.z + Math.sin(angle) * radius, 0, 0.03, 0);
		}
	}

	/** The spot around the impact with the clearest view of both the impact and the falling bomb. */
	private Vec3 findGroundCamera() {
		Vec3 target = impact.add(0, 1.5, 0);
		Vec3 sky = bombPosition(NukeTimeline.GROUND_SHOT);
		Vec3 best = target.add(0, 6, 0);
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int height : new int[]{3, 7, 12}) {
			for (int i = 0; i < 12; i++) {
				double angle = startAngle + i * Math.PI / 6;
				Vec3 wanted = target.add(Math.cos(angle) * GROUND_CAMERA_DISTANCE, height, Math.sin(angle) * GROUND_CAMERA_DISTANCE);
				Vec3 free = clear(target, wanted);
				double score = free.distanceTo(target) - height * 0.4 + (clear(free, sky).distanceTo(sky) < 2 ? 8 : 0);
				if (score > bestScore + 0.01) {
					bestScore = score;
					best = free;
				}
			}
		}
		return best;
	}

	/** The end of the line, or a point just before the first block in the way. */
	private Vec3 clear(Vec3 from, Vec3 to) {
		HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) {
			return to;
		}
		double distance = Math.max(0, hit.getLocation().distanceTo(from) - 0.6);
		return from.add(to.subtract(from).normalize().scale(distance));
	}

	/** Called for every frame. Returns null while the player's own camera is used. */
	public static View view(float partialTick) {
		return current != null && NukeTimeline.isCinematic(current.time) ? current.findView(partialTick) : null;
	}

	/** The cutscene's field of view in degrees, or the given one while the player's own camera is used. */
	public static float fov(float partialTick, float normal) {
		NukeCutscene scene = current;
		if (scene == null || !NukeTimeline.isCinematic(scene.time)) {
			return normal;
		}
		if (scene.groundCamera == null) {
			return (float) MAX_FOV;
		}
		double distance = scene.groundCamera.distanceTo(scene.smoothBomb(partialTick));
		return (float) Math.clamp(Math.toDegrees(2 * Math.atan(GROUND_VIEW_HEIGHT / 2 / distance)), MIN_FOV, MAX_FOV);
	}

	private Vec3 smoothBomb(float partialTick) {
		// The same straight line between ticks that the entity is drawn on.
		return bombPosition(time - 1).lerp(bombPosition(time), partialTick);
	}

	private View findView(float partialTick) {
		Vec3 bombNow = smoothBomb(partialTick);
		if (groundCamera == null) {
			double angle = startAngle + 0.5 + (time + partialTick) * 0.012;
			Vec3 camera = bombNow.add(Math.cos(angle) * 10, 4.5, Math.sin(angle) * 10);
			return look(camera, bombNow.add(0, -1.5, 0), 0);
		}
		Vec3 target = bombNow.lerp(impact.add(0, 1, 0), 0.15);
		double shake = 0;
		if (time >= NukeTimeline.IMPACT) {
			double age = time - NukeTimeline.IMPACT + partialTick;
			target = target.lerp(impact.add(0, 5, 0), Math.min(1, age / 20));
			shake = 3 * Math.exp(-age / 9);
		}
		return look(groundCamera, target, shake);
	}

	private View look(Vec3 from, Vec3 to, double shake) {
		Vec3 way = to.subtract(from);
		double yaw = Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
		double pitch = -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
		double wobble = System.nanoTime() / 1.0e9;
		return new View(from, (float) (yaw + shake * Math.sin(wobble * 47)), (float) Math.clamp(pitch + shake * Math.sin(wobble * 61), -90.0, 90.0));
	}

	/**
	 * Draws over the picture. Returns true if the HUD should be left out: during the cutscene there
	 * are only film bars, the gift message and the fades.
	 */
	public static boolean extractInsteadOfHud(GuiGraphicsExtractor graphics) {
		if (current == null || !NukeTimeline.isCinematic(current.time)) {
			return false;
		}
		int bar = graphics.guiHeight() / 9;
		graphics.fill(0, 0, graphics.guiWidth(), bar, 0xFF000000);
		graphics.fill(0, graphics.guiHeight() - bar, graphics.guiWidth(), graphics.guiHeight(), 0xFF000000);
		GiftNotification.extract(graphics, graphics.guiHeight() - bar + 10);
		extractFade(graphics);
		return true;
	}

	public static void extractFade(GuiGraphicsExtractor graphics) {
		if (current == null) {
			return;
		}
		float partialTick = current.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		int alpha = (int) Math.round(255 * NukeTimeline.blackness(current.time + partialTick));
		if (alpha > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24);
		}
	}
}
