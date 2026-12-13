package org.openflexo.p2pp;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;
import org.openflexo.p2pp.mini.EditGenerator;
import org.openflexo.p2pp.mini.MiniCorpus;
import org.openflexo.p2pp.mini.MiniParseException;
import org.openflexo.p2pp.mini.MiniTarget;
import org.openflexo.p2pp.testing.matrix.EditCase;
import org.openflexo.p2pp.testing.matrix.EditMatrix;

/**
 * The matrix of pairs of edits of Mini (P2PP-F-3): two edits of the same list (add, remove, move, at the first, middle and last position)
 * applied in the same update, on every list of every source of the corpus (see {@link EditGenerator#generatePairs}), checked against the
 * invariants of the harness (see {@link EditMatrix}). One test per list and pair of edits ({@code pair-param/remove-last+add-first}...).
 * <p>
 * The groups that show a known defect are listed in {@code pair-matrix-known-defects.txt}.
 */
@RunWith(Parameterized.class)
public class TestMiniPairMatrix {

	@Parameters(name = "{0}")
	public static Collection<Object[]> groups() throws IOException, MiniParseException {
		List<EditCase> cases = new ArrayList<>();
		for (Map.Entry<String, String> source : MiniCorpus.load().entrySet()) {
			cases.addAll(EditGenerator.generatePairs(source.getKey(), source.getValue()));
		}
		return EditMatrix.group(cases);
	}

	private final String signature;
	private final List<EditCase> cases;

	public TestMiniPairMatrix(String signature, List<EditCase> cases) {
		this.signature = signature;
		this.cases = cases;
	}

	@Test
	public void invariantsHold() throws Exception {
		EditMatrix.run(new MiniTarget(), signature, cases, EditMatrix.knownDefects(TestMiniPairMatrix.class, "/pair-matrix-known-defects.txt").get(signature));
	}
}
