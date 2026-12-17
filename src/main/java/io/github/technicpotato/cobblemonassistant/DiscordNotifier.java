package io.github.technicpotato.cobblemonassistant;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Sends new finds to the player's Discord webhook. Messages are built on the game thread, then
 * queued for a background thread, which does the waiting.
 *
 * Exceptions here are logged by type only, because their messages can contain the webhook URL.
 */
class DiscordNotifier {
	static final int UNREACHABLE = 0;

	// Four full embeds stay below Discord's limit of 6000 characters per message.
	private static final int MAX_LINES = 15;
	private static final int MAX_LINE_LENGTH = 90;
	// Discord allows about 5 requests every 2 seconds.
	private static final Duration PAUSE = Duration.ofMillis(500);
	private static final Duration TIMEOUT = Duration.ofSeconds(10);
	private static final int MAX_RETRY_SECONDS = 60;
	private static final int TOO_MANY_REQUESTS = 429;

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

	// One thread, so it's also the queue: messages wait their turn.
	private final ExecutorService sender = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Cobblemon Assistant Discord");
		thread.setDaemon(true); // Otherwise it would keep the game from closing.
		return thread;
	});

	/** Queues one message covering every find whose category has notifications on. */
	void report(List<PokemonScanner.Match> found, Vec3 playerPos) {
		String url = Config.webhookUrl();
		if (url.isEmpty()) return;

		List<PokemonScanner.Match> matches = found.stream()
				.filter(match -> Config.notifies(match.category()))
				.toList();
		if (matches.isEmpty()) return;

		Map<Category, List<String>> lines = new EnumMap<>(Category.class);
		for (PokemonScanner.Match match : matches) {
			lines.computeIfAbsent(match.category(), category -> new ArrayList<>()).add(describe(match, playerPos));
		}
		JsonArray embeds = new JsonArray();
		lines.forEach((category, text) ->
				embeds.add(embed(category.displayName().getString(), Config.color(category), text)));

		String summary = matches.size() == 1
				? "Found " + HudList.label(matches.getFirst().sighting())
				: "Found " + matches.size() + " Pokémon";
		String body = body(summary, embeds);
		queue(url, body, status -> {});
	}

	/** @param onStatus gets what send returns, on the background thread */
	void sendTest(String url, IntConsumer onStatus) {
		JsonArray embeds = new JsonArray();
		embeds.add(embed("Test", Config.color(Category.SHINY), List.of("Notifications are working.")));
		queue(url, body("Cobblemon Assistant", embeds), onStatus);
	}

	private void queue(String url, String body, IntConsumer onStatus) {
		sender.execute(() -> {
			try {
				onStatus.accept(send(url, body));
				Thread.sleep(PAUSE);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	private static String describe(PokemonScanner.Match match, Vec3 playerPos) {
		PokemonScanner.Sighting sighting = match.sighting();
		long distance = Math.round(Math.sqrt(sighting.pos().distToCenterSqr(playerPos)));
		return describe(HudList.label(sighting), sighting.level(), distance, sighting.pos());
	}

	/** @param label the name with its icons, e.g. "★ Pikachu" */
	static String describe(String label, int level, long distance, BlockPos pos) {
		return "%s · Lv %d · %dm away at %s".formatted(label, level, distance, pos.toShortString());
	}

	/** A card with a coloured bar down its side. */
	static JsonObject embed(String title, int color, List<String> lines) {
		String text = lines.stream()
				.limit(MAX_LINES)
				.map(DiscordNotifier::truncateLine)
				.collect(Collectors.joining("\n"));
		int extra = lines.size() - MAX_LINES;
		if (extra > 0) text += "\n…and " + extra + " more";

		JsonObject embed = new JsonObject();
		embed.addProperty("title", title);
		embed.addProperty("description", text);
		embed.addProperty("color", color);
		return embed;
	}

	private static String truncateLine(String line) {
		if (line.codePointCount(0, line.length()) <= MAX_LINE_LENGTH) return line;
		int end = line.offsetByCodePoints(0, MAX_LINE_LENGTH - 1);
		return line.substring(0, end) + "…";
	}

	/** @param summary shown above the embeds, because phone notifications may not preview those */
	static String body(String summary, JsonArray embeds) {
		JsonObject mentions = new JsonObject();
		mentions.add("parse", new JsonArray()); // Never ping anyone, whatever the text says.
		JsonObject body = new JsonObject();
		body.addProperty("content", summary);
		body.add("embeds", embeds);
		body.add("allowed_mentions", mentions);
		return body.toString();
	}

	/** Returns Discord's HTTP status, or UNREACHABLE. */
	private int send(String url, String body) throws InterruptedException {
		try {
			HttpResponse<Void> response = post(url, body);
			if (response.statusCode() == TOO_MANY_REQUESTS) {
				Thread.sleep(retryDelay(response));
				response = post(url, body);
			}
			if (response.statusCode() / 100 != 2) {
				CobblemonAssistant.LOG.warn("Discord didn't accept a notification: HTTP {}", response.statusCode());
			}
			return response.statusCode();
		} catch (IOException | RuntimeException e) {
			CobblemonAssistant.LOG.warn("Can't reach Discord: {}", e.getClass().getSimpleName());
			return UNREACHABLE;
		}
	}

	private HttpResponse<Void> post(String url, String body) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(TIMEOUT)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
		return http.send(request, HttpResponse.BodyHandlers.discarding());
	}

	/** How long Discord asked us to wait, within reason. */
	private static Duration retryDelay(HttpResponse<?> response) {
		double seconds = response.headers().firstValue("Retry-After")
				.filter(text -> text.matches("\\d+(\\.\\d+)?"))
				.map(Double::parseDouble)
				.orElse(1.0);
		return Duration.ofSeconds(Math.clamp((long) Math.ceil(seconds), 1, MAX_RETRY_SECONDS));
	}
}
