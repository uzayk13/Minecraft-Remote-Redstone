package com.remoteredstone;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bridges the mod to the localhost control server.
 *
 * <p>The control server (see the {@code web/} folder) is the single source of truth for the
 * on/off state. This class polls {@code GET /state} once per second on a background thread and
 * caches the result in {@link #desiredOn}; the block entity tickers read that cached value and
 * flip their blocks to match. In-game right-clicks and the web dashboard are both just inputs
 * that flip the server state via {@code POST /toggle} (etc.).
 */
public final class RemoteState {
	// Override with -Dremoteredstone.url=http://host:port if you run the server elsewhere.
	private static final String BASE_URL =
		System.getProperty("remoteredstone.url", "http://localhost:8080");

	private static final long POLL_SECONDS = 1L;

	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(2))
		.build();

	/** Latest known desired state from the control server. Read by block-entity tickers. */
	private static final AtomicBoolean desiredOn = new AtomicBoolean(false);

	/** Avoids spamming the log when the control server is down. */
	private static volatile boolean reachable = true;

	private static ScheduledExecutorService poller;

	private RemoteState() {}

	public static boolean isOn() {
		return desiredOn.get();
	}

	/** Starts the background poller. Safe to call once per server start. */
	public static synchronized void start() {
		if (poller != null) {
			return;
		}
		poller = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "remoteredstone-poller");
			t.setDaemon(true);
			return t;
		});
		poller.scheduleAtFixedRate(RemoteState::poll, 0, POLL_SECONDS, TimeUnit.SECONDS);
		RemoteRedstone.LOGGER.info("[Remote Redstone] Polling {} every {}s", BASE_URL, POLL_SECONDS);
	}

	public static synchronized void stop() {
		if (poller != null) {
			poller.shutdownNow();
			poller = null;
		}
	}

	private static void poll() {
		try {
			HttpRequest req = HttpRequest.newBuilder(URI.create(BASE_URL + "/state"))
				.timeout(Duration.ofSeconds(2))
				.GET()
				.build();
			HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
			boolean on = parseOn(res.body());
			desiredOn.set(on);
			if (!reachable) {
				reachable = true;
				RemoteRedstone.LOGGER.info("[Remote Redstone] Reconnected to control server");
			}
		} catch (Exception e) {
			if (reachable) {
				reachable = false;
				RemoteRedstone.LOGGER.warn("[Remote Redstone] Control server unreachable ({}). "
					+ "Holding last state. Is the web server running?", e.getMessage());
			}
		}
	}

	/** Minimal extractor for {@code {"on":true,...}} — avoids pulling in a JSON dependency. */
	private static boolean parseOn(String body) {
		if (body == null) {
			return false;
		}
		String compact = body.replace(" ", "");
		return compact.contains("\"on\":true");
	}

	// --- outbound controls (used by in-game right-click) ----------------------

	/** Fire-and-forget toggle of the server state. Runs off the game thread. */
	public static void requestToggle() {
		sendAsync("/toggle");
	}

	public static void requestSet(boolean on) {
		sendAsync(on ? "/on" : "/off");
	}

	private static void sendAsync(String path) {
		HttpRequest req = HttpRequest.newBuilder(URI.create(BASE_URL + path))
			.timeout(Duration.ofSeconds(2))
			.POST(HttpRequest.BodyPublishers.noBody())
			.build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString())
			.exceptionally(e -> {
				RemoteRedstone.LOGGER.warn("[Remote Redstone] Failed to POST {}: {}", path, e.getMessage());
				return null;
			});
	}
}
