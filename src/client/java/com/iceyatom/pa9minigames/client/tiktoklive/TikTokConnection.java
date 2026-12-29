package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.tiktoklive.GiftTracker;
import io.github.jwdeveloper.tiktok.api.data.events.TikTokConnectedEvent;
import io.github.jwdeveloper.tiktok.api.data.events.TikTokDisconnectedEvent;
import io.github.jwdeveloper.tiktok.api.data.events.TikTokLiveEndedEvent;
import io.github.jwdeveloper.tiktok.api.data.events.websocket.TikTokWebsocketMessageEvent;
import io.github.jwdeveloper.tiktok.api.data.models.gifts.GiftComboStateType;
import io.github.jwdeveloper.tiktok.api.exceptions.TikTokLiveOfflineHostException;
import io.github.jwdeveloper.tiktok.api.exceptions.TikTokLiveUnknownHostException;
import io.github.jwdeveloper.tiktok.api.live.LiveClient;
import io.github.jwdeveloper.tiktok.api.messages.webcast.WebcastGiftMessage;
import io.github.jwdeveloper.tiktok.client.TikTokLive;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.time.Duration;
import java.util.function.Consumer;

/**
 * The connection to one TikTok live stream, with chat messages for every change. All fields belong to
 * the client thread; the library's callbacks run on its own threads and are passed over with
 * {@link Minecraft#execute}. Each attempt is a {@link Session}, and anything from an old one is ignored.
 */
final class TikTokConnection {
	enum State { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING }

	private static final long[] RETRY_DELAYS_MS = {5_000, 10_000, 20_000, 40_000, 60_000};
	private static final long CONNECT_TIMEOUT_MS = 45_000;
	/** Only a connection that lasted this long resets the retry count, so a flapping one gives up. */
	private static final long STABLE_MS = 60_000;

	private static final class Session {
		volatile LiveClient client;
		volatile boolean cancelled;
		volatile boolean opened;
	}

	private final Minecraft minecraft;
	private final Consumer<GiftTracker.Message> onGift;
	private State state = State.DISCONNECTED;
	private String username = "";
	private Component status = Component.translatable("tiktoklive.status.disconnected");
	private Session session;
	/** Reconnect attempts since the last stable connection; 0 for the first connection. */
	private int retries;
	private long startedAt;
	private long retryAt;

	TikTokConnection(Minecraft minecraft, Consumer<GiftTracker.Message> onGift) {
		this.minecraft = minecraft;
		this.onGift = onGift;
	}

	State state() {
		return state;
	}

	Component status() {
		return status;
	}

	void connect(String user) {
		closeSession();
		username = user;
		retries = 0;
		announce("connecting", ChatFormatting.GRAY, user);
		open(State.CONNECTING);
	}

	/** Disconnects because the player asked to. */
	void disconnect() {
		if (state != State.DISCONNECTED) {
			stop("disconnected_from", ChatFormatting.GRAY, username);
		}
	}

	/** Disconnects without a chat message, when the world closes. */
	void close() {
		closeSession();
		state = State.DISCONNECTED;
		status = Component.translatable("tiktoklive.status.disconnected");
	}

	void tick(long now) {
		if (state == State.RECONNECTING && session == null && now >= retryAt) {
			open(State.RECONNECTING);
		} else if (session != null && !session.opened && now - startedAt > CONNECT_TIMEOUT_MS) {
			failed(Component.translatable("tiktoklive.error.timeout"));
		} else if (state == State.CONNECTED && retries > 0 && now - startedAt > STABLE_MS) {
			retries = 0;
		}
	}

	private void open(State newState) {
		Session current = new Session();
		session = current;
		state = newState;
		startedAt = System.currentTimeMillis();
		String user = username;
		runInBackground(() -> {
			try {
				LiveClient client = TikTokLive.newClient(user)
						.configure(settings -> settings.getHttpSettings().setTimeout(Duration.ofSeconds(10)))
						.onEvent(TikTokConnectedEvent.class, (c, e) -> {
							current.opened = true;
							post(current, this::opened);
						})
						.onEvent(TikTokLiveEndedEvent.class, (c, e) -> post(current, this::ended))
						.onEvent(TikTokDisconnectedEvent.class, (c, e) -> {
							// Without a close code this only repeats the exception that connect() throws.
							if (!e.isUnknownCloseCode()) {
								post(current, () -> dropped(current, e));
							}
						})
						.onEvent(TikTokWebsocketMessageEvent.class, (c, e) -> onMessage(current, e))
						.build();
				current.client = client;
				if (!current.cancelled) {
					client.connect();
				}
				if (current.cancelled) {
					client.disconnect();
				}
			} catch (TikTokLiveUnknownHostException e) {
				post(current, () -> stop("not_found", ChatFormatting.RED, user));
			} catch (TikTokLiveOfflineHostException e) {
				post(current, this::offline);
			} catch (Throwable t) {
				PA9Minigames.LOGGER.warn("Could not connect to TikTok Live", t);
				post(current, () -> failed(describe(t)));
			}
		});
	}

	/** Runs on the library's thread. */
	private void onMessage(Session current, TikTokWebsocketMessageEvent event) {
		// Messages from before the connection opened are history: those gifts were sent earlier.
		if (!current.opened || !"WebcastGiftMessage".equals(event.getMessage().getMethod())) {
			return;
		}
		try {
			WebcastGiftMessage gift = WebcastGiftMessage.parseFrom(event.getMessage().getPayload());
			GiftTracker.Message message = toMessage(gift);
			post(current, () -> onGift.accept(message));
		} catch (Exception e) {
			PA9Minigames.LOGGER.warn("Could not read a TikTok gift message", e);
		}
	}

	private static GiftTracker.Message toMessage(WebcastGiftMessage gift) {
		// Only type 1 gifts can be sent as a combo. Every other gift is one message.
		boolean combo = gift.getGift().getType() == 1;
		boolean finished = !combo || GiftComboStateType.fromNumber(gift.getSendType()) == GiftComboStateType.Finished;
		String id = combo && gift.getGroupId() != 0 ? Long.toString(gift.getGroupId())
				: !gift.getOrderId().isEmpty() ? gift.getOrderId()
				: Long.toString(gift.getCommon().getMsgId());
		String handle = gift.getUser().getUsername();
		String name = gift.getUser().getNickname();
		return new GiftTracker.Message(gift.getUser().getId() + ":" + gift.getGiftId() + ":" + id,
				handle, name.isBlank() ? handle : name, gift.getGift().getName(), gift.getComboCount(), finished);
	}

	private void opened() {
		boolean again = state == State.RECONNECTING;
		state = State.CONNECTED;
		startedAt = System.currentTimeMillis();
		announce(again ? "reconnected" : "connected", ChatFormatting.GREEN, username);
	}

	private void ended() {
		stop("ended", ChatFormatting.YELLOW, username);
	}

	private void offline() {
		// Offline right after a drop means the stream finished while we were away.
		stop(state == State.RECONNECTING ? "ended" : "offline", state == State.RECONNECTING ? ChatFormatting.YELLOW : ChatFormatting.RED, username);
	}

	private void dropped(Session current, TikTokDisconnectedEvent event) {
		PA9Minigames.LOGGER.info("TikTok Live connection closed: {} {}", event.getCode(), event.getReason());
		if (!current.opened) {
			failed(Component.translatable("tiktoklive.error.refused", event.getCode()));
			return;
		}
		scheduleRetry(Component.translatable("tiktoklive.error.dropped"));
	}

	/** A connection attempt failed. The first one stops here; after a drop there may be more tries. */
	private void failed(Component reason) {
		if (state == State.RECONNECTING) {
			scheduleRetry(reason);
		} else {
			stop("failed", ChatFormatting.RED, username, reason);
		}
	}

	private void scheduleRetry(Component reason) {
		closeSession();
		if (retries >= RETRY_DELAYS_MS.length) {
			stop("gave_up", ChatFormatting.RED, username, reason);
			return;
		}
		long delay = RETRY_DELAYS_MS[retries++];
		state = State.RECONNECTING;
		retryAt = System.currentTimeMillis() + delay;
		announce("retrying", ChatFormatting.YELLOW, reason, delay / 1000, retries, RETRY_DELAYS_MS.length);
	}

	private void stop(String key, ChatFormatting color, Object... args) {
		closeSession();
		state = State.DISCONNECTED;
		announce(key, color, args);
	}

	private void closeSession() {
		Session old = session;
		session = null;
		if (old != null) {
			old.cancelled = true;
			LiveClient client = old.client;
			if (client != null) {
				runInBackground(client::disconnect);
			}
		}
	}

	private void announce(String key, ChatFormatting color, Object... args) {
		status = Component.translatable("tiktoklive.status." + key, args).withStyle(color);
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable("tiktoklive.chat", status));
	}

	/** Runs the task on the client thread, unless this attempt has been replaced or closed by then. */
	private void post(Session current, Runnable task) {
		minecraft.execute(() -> {
			if (session == current) {
				task.run();
			}
		});
	}

	private static Component describe(Throwable t) {
		String text = String.valueOf(t.getMessage());
		if (text.contains("429") || text.contains("rate limit")) {
			return Component.translatable("tiktoklive.error.rate_limit");
		}
		return Component.translatable("tiktoklive.error.network");
	}

	private static void runInBackground(Runnable task) {
		Thread.ofPlatform().daemon().name("PA9 TikTok Live").start(task);
	}
}
