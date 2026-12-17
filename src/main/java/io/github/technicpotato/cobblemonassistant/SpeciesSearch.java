package io.github.technicpotato.cobblemonassistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Finds species by name, ignoring punctuation and accents and allowing small typos. */
final class SpeciesSearch {
	record Entry(String id, String name, String key) {}

	private record Typo(Entry entry, int distance) {}

	// Sorted, so matches come out in alphabetical order.
	private final List<Entry> entries;

	SpeciesSearch(Map<String, String> namesById) {
		entries = namesById.entrySet().stream()
				.map(e -> new Entry(e.getKey(), e.getValue(), normalise(e.getValue())))
				.sorted(Comparator.comparing(Entry::key))
				.toList();
	}

	List<Entry> find(String query, int limit) {
		String key = normalise(query);
		if (key.isEmpty()) return List.of();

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
		if (found.isEmpty()) found = findTypos(key);
		return found.stream().limit(limit).toList();
	}

	private List<Entry> findTypos(String key) {
		// Two edits would turn a short word into almost anything.
		int maxDistance = key.length() < 5 ? 1 : 2;
		return entries.stream()
				.map(entry -> new Typo(entry, editDistance(key, entry.key())))
				.filter(typo -> typo.distance() <= maxDistance)
				.sorted(Comparator.comparingInt(Typo::distance))
				.map(Typo::entry)
				.toList();
	}

	static boolean matches(String name, String query) {
		return normalise(name).contains(normalise(query));
	}

	/** "Mr. Mime" becomes "mrmime", and "Flabébé" becomes "flabebe". */
	static String normalise(String text) {
		// Only these symbols tell the two Nidoran apart.
		String spelled = text.replace('♀', 'f').replace('♂', 'm');
		// NFD separates accents from their letters, so the regex below can drop them.
		String split = Normalizer.normalize(spelled, Normalizer.Form.NFD);
		return split.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
	}

	/** Levenshtein distance: the fewest inserts, deletes and substitutions that turn a into b. */
	static int editDistance(String a, String b) {
		// distance[i][j] compares the first i characters of a with the first j of b.
		int[][] distance = new int[a.length() + 1][b.length() + 1];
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
