package io.github.technicpotato.cobblemonassistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Finds species by name, forgiving punctuation, accents and small typos.
 * Plain Java with no Minecraft types, so it can be understood and tested on its own.
 */
final class SpeciesSearch {
	/**
	 * One species that can be found.
	 *
	 * @param id   what gets saved, e.g. "cobblemon:mrmime"
	 * @param name what the player sees, e.g. "Mr. Mime"
	 * @param key  the normalised name that searches compare against, e.g. "mrmime"
	 */
	record Entry(String id, String name, String key) {}

	private record Typo(Entry entry, int distance) {}

	// In alphabetical order, so anything picked out of it in order is alphabetical too.
	private final List<Entry> entries;

	/** @param namesById display names by species ID. Build this once, not on every keystroke. */
	SpeciesSearch(Map<String, String> namesById) {
		entries = namesById.entrySet().stream()
				.map(e -> new Entry(e.getKey(), e.getValue(), normalise(e.getValue())))
				.sorted(Comparator.comparing(Entry::key))
				.toList();
	}

	/** The best matches, best first. Empty if the query has no letters or digits. */
	List<Entry> find(String query, int limit) {
		String key = normalise(query);
		if (key.isEmpty()) return List.of();

		// Three piles, joined in order at the end. Each stays alphabetical.
		List<Entry> exact = new ArrayList<>();
		List<Entry> startsWith = new ArrayList<>();
		List<Entry> contains = new ArrayList<>();
		for (Entry entry : entries) {
			if (entry.key().equals(key)) exact.add(entry);
			else if (entry.key().startsWith(key)) startsWith.add(entry);
			else if (entry.key().contains(key)) contains.add(entry);
		}

		List<Entry> found = exact;
		found.addAll(startsWith);
		found.addAll(contains);
		// Only guess at typos when nothing really matched, so guesses never crowd out real matches.
		if (found.isEmpty()) found = findTypos(key);
		return found.stream().limit(limit).toList();
	}

	private List<Entry> findTypos(String key) {
		// In a short word, two edits change most of it, so almost anything would match.
		int maxDistance = key.length() < 5 ? 1 : 2;
		return entries.stream()
				.map(entry -> new Typo(entry, editDistance(key, entry.key())))
				.filter(typo -> typo.distance() <= maxDistance)
				// Closest first. Equal distances keep their alphabetical order.
				.sorted(Comparator.comparingInt(Typo::distance))
				.map(Typo::entry)
				.toList();
	}

	/** Whether a name contains the query, ignoring the same things find does. */
	static boolean matches(String name, String query) {
		return normalise(name).contains(normalise(query));
	}

	/** Reduces text to lowercase letters and digits: "Mr. Mime" to "mrmime", "Flabébé" to "flabebe". */
	static String normalise(String text) {
		// The symbols are all that tells the two Nidoran apart, and their IDs end in f and m.
		String spelled = text.replace('♀', 'f').replace('♂', 'm');
		// NFD splits "é" into "e" and a separate accent character.
		String split = Normalizer.normalize(spelled, Normalizer.Form.NFD);
		// \p{L} is any letter and \p{N} any digit. Accents are neither, so they go too.
		return split.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
	}

	/**
	 * The Levenshtein distance: the fewest single-character inserts, deletes and substitutions
	 * that turn a into b.
	 */
	static int editDistance(String a, String b) {
		// distance[i][j] is the answer for just the first i characters of a and the first j of b.
		int[][] distance = new int[a.length() + 1][b.length() + 1];
		// To or from an empty string, every character is a delete or an insert.
		for (int i = 0; i < a.length() + 1; i++) {
			distance[i][0] = i;
		}
		for (int j = 0; j < b.length() + 1; j++) {
			distance[0][j] = j;
		}
		for (int i = 1; i < a.length() + 1; i++) {
			for (int j = 1; j < b.length() + 1; j++) {
				int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				int delete = distance[i - 1][j] + 1;
				int insert = distance[i][j - 1] + 1;
				int substitute = distance[i - 1][j - 1] + cost;
				distance[i][j] = Math.min(Math.min(delete, insert), substitute);
			}
		}
		return distance[a.length()][b.length()];
	}
}
