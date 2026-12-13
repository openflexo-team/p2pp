package org.openflexo.p2pp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;
import org.openflexo.p2pp.mini.EditGenerator;
import org.openflexo.p2pp.mini.MiniCorpus;
import org.openflexo.p2pp.mini.MiniTarget;
import org.openflexo.p2pp.testing.matrix.EditCase;
import org.openflexo.p2pp.testing.matrix.EditCaseChecker;

/**
 * The measure of the edit matrices of Mini (P2PP-F-3): every case of the matrix of single edits and of the matrix of pairs is checked, and
 * the failures are counted by matrix, list and invariant, then by group, into {@code build/matrix-measure.txt}. It never fails: the
 * matrices fail; this tells how far they are from passing.
 */
public class TestMiniMatrixMeasure {

	@Test
	public void measure() throws Exception {
		StringBuilder sb = new StringBuilder();
		measure("single edits", false, sb);
		measure("pairs of edits", true, sb);
		File out = new File("build/matrix-measure.txt");
		Files.createDirectories(out.getParentFile().toPath());
		Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
		System.out.println(sb);
	}

	private static void measure(String title, boolean pairs, StringBuilder sb) throws Exception {
		List<EditCase> cases = new ArrayList<>();
		for (Map.Entry<String, String> source : MiniCorpus.load().entrySet()) {
			cases.addAll(pairs ? EditGenerator.generatePairs(source.getKey(), source.getValue())
					: EditGenerator.generate(source.getKey(), source.getValue()));
		}
		MiniTarget target = new MiniTarget();
		Map<String, int[]> byKind = new TreeMap<>();
		Map<String, Integer> byInvariant = new TreeMap<>();
		Map<String, int[]> byGroup = new TreeMap<>();
		Map<String, String> examples = new TreeMap<>();
		List<String> failing = new ArrayList<>();
		int failed = 0;
		for (EditCase c : cases) {
			List<String> failures;
			try {
				failures = EditCaseChecker.check(target, c);
			} catch (Throwable t) {
				failures = List.of("exception: " + t);
			}
			int[] k = byKind.computeIfAbsent(c.kind, x -> new int[2]);
			int[] g = byGroup.computeIfAbsent(c.signature(), x -> new int[2]);
			k[1]++;
			g[1]++;
			if (!failures.isEmpty()) {
				failed++;
				String derivedRow = failures.get(0).contains("\n") ? failures.get(0).substring(0, failures.get(0).indexOf('\n')) : failures.get(0);
				failing.add(c.signature() + " " + c.sourceName + " " + c.edits + " | " + derivedRow);
				examples.putIfAbsent(c.signature(), c.sourceName + " " + c.edits + "\n      " + failures.get(0).replace("\n", "\n      "));
				k[0]++;
				g[0]++;
				for (String f : failures) {
					String invariant = f.substring(0, Math.max(0, f.indexOf(':'))).trim();
					byInvariant.merge(invariant, 1, Integer::sum);
				}
			}
		}
		sb.append("== ").append(title).append(": ").append(failed).append(" of ").append(cases.size()).append(" cases fail\n");
		sb.append("-- by list or kind of edit (failing / cases)\n");
		byKind.forEach((k, v) -> sb.append(String.format("  %-22s %5d / %5d%n", k, v[0], v[1])));
		sb.append("-- by invariant (failures)\n");
		byInvariant.forEach((k, v) -> sb.append(String.format("  %-22s %5d%n", k, v)));
		sb.append("-- failing cases\n");
		failing.forEach(f -> sb.append("  ").append(f).append("\n"));
		sb.append("-- failing groups (failing / cases)\n");
		byGroup.forEach((k, v) -> {
			if (v[0] > 0) {
				sb.append(String.format("  %-50s %4d / %4d%n", k, v[0], v[1]));
				sb.append("    e.g. ").append(examples.get(k)).append("\n");
			}
		});
	}
}
