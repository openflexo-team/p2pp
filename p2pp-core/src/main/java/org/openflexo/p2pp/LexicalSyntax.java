/**
 * 
 * Copyright (c) 2026, Openflexo
 * 
 * This file is part of p2pp, a component of the software infrastructure 
 * developed at Openflexo.
 * 
 * 
 * Openflexo is dual-licensed under the European Union Public License (EUPL, either 
 * version 1.1 of the License, or any later version ), which is available at 
 * https://joinup.ec.europa.eu/software/page/eupl/licence-eupl
 * and the GNU General Public License (GPL, either version 3 of the License, or any 
 * later version), which is available at http://www.gnu.org/licenses/gpl.html .
 * 
 * You can redistribute it and/or modify under the terms of either of these licenses
 * 
 * If you choose to redistribute it and/or modify under the terms of the GNU GPL, you
 * must include the following additional permission.
 *
 *          Additional permission under GNU GPL version 3 section 7
 *
 *          If you modify this Program, or any covered work, by linking or 
 *          combining it with software containing parts covered by the terms 
 *          of EPL 1.0, the licensors of this Program grant you additional permission
 *          to convey the resulting work. * 
 * 
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY 
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A 
 * PARTICULAR PURPOSE. 
 *
 * See http://www.openflexo.org/license.html for details.
 * 
 * 
 * Please contact Openflexo (openflexo-contacts@openflexo.org)
 * or visit www.openflexo.org if you need additional information.
 * 
 */

package org.openflexo.p2pp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the re-indentation of a text ({@link Reindenter}) needs to know of the lexical syntax of a language, beyond its printing
 * specification: how comments are written, which pairs of delimiters a row continuing a statement is aligned in, which pairs a row
 * closing them goes back to the row of their opening, and how string literals are delimited (a delimiter inside a string literal is not
 * one).
 * <p>
 * A language gives its own by overriding {@link P2PPNode#getLexicalSyntax()} on its root node; {@link #C_STYLE} is the default.
 * Immutable: the {@code with...} methods return a new syntax.
 */
public class LexicalSyntax {

	/**
	 * {@code //} and {@code /* ... *&#47;} comments, alignment in {@code ( )} and {@code [ ]}, string literals between {@code "} or
	 * {@code '} with {@code \} as escape: FML, B and Mini. Braces are not alignment delimiters: a block brace is followed by a line
	 * break, and a brace inside a statement is rare. They are block delimiters: a row of a statement starting with the brace that closes
	 * one opened on an earlier row of the statement goes back to the indentation of that row, as {@code )} and {@code ]} do.
	 */
	public static final LexicalSyntax C_STYLE = new LexicalSyntax("//", "/*", "*/", Collections.emptyList(), "\"'", '\\')
			.withAlignmentDelimiters("(", ")").withAlignmentDelimiters("[", "]").withBlockDelimiters("{", "}");

	private final String lineComment;
	private final String blockCommentStart;
	private final String blockCommentEnd;
	private final List<String[]> alignmentDelimiters;
	private final List<String[]> blockDelimiters;
	private final String stringDelimiters;
	private final Character escape;

	/**
	 * @param lineComment
	 *            the prefix of a comment ending with its row, or null
	 * @param blockCommentStart
	 *            the start of a comment that may span several rows, or null
	 * @param blockCommentEnd
	 *            its end, or null
	 * @param alignmentDelimiters
	 *            pairs {open, close}: a row continuing a statement inside a pair left open is aligned on the text after its opening
	 * @param stringDelimiters
	 *            each character delimits a string literal, up to the same character on the same row (empty: none)
	 * @param escape
	 *            the character escaping the next one inside a string literal, or null
	 */
	public LexicalSyntax(String lineComment, String blockCommentStart, String blockCommentEnd, List<String[]> alignmentDelimiters,
			String stringDelimiters, Character escape) {
		this(lineComment, blockCommentStart, blockCommentEnd, alignmentDelimiters, Collections.emptyList(), stringDelimiters, escape);
	}

	/**
	 * @param blockDelimiters
	 *            pairs {open, close} that are not alignment delimiters: a row continuing a statement and starting with the closing of a
	 *            pair opened on an earlier row of the statement goes back to the indentation of that row (as it does for an alignment
	 *            pair)
	 * @see #LexicalSyntax(String, String, String, List, String, Character)
	 */
	public LexicalSyntax(String lineComment, String blockCommentStart, String blockCommentEnd, List<String[]> alignmentDelimiters,
			List<String[]> blockDelimiters, String stringDelimiters, Character escape) {
		this.lineComment = lineComment;
		this.blockCommentStart = blockCommentStart;
		this.blockCommentEnd = blockCommentEnd;
		this.alignmentDelimiters = pairs(alignmentDelimiters);
		this.blockDelimiters = pairs(blockDelimiters);
		this.stringDelimiters = stringDelimiters != null ? stringDelimiters : "";
		this.escape = escape;
	}

	private static List<String[]> pairs(List<String[]> delimiters) {
		List<String[]> pairs = new ArrayList<>();
		for (String[] pair : delimiters) {
			if (pair.length != 2 || pair[0] == null || pair[0].isEmpty() || pair[1] == null || pair[1].isEmpty()) {
				throw new IllegalArgumentException("A pair of delimiters is {open, close}, both non-empty");
			}
			pairs.add(new String[] { pair[0], pair[1] });
		}
		return Collections.unmodifiableList(pairs);
	}

	/** This syntax, with one more pair of alignment delimiters ({@code withAlignmentDelimiters("{", "}")}) */
	public LexicalSyntax withAlignmentDelimiters(String open, String close) {
		List<String[]> pairs = new ArrayList<>(alignmentDelimiters);
		pairs.add(new String[] { open, close });
		return new LexicalSyntax(lineComment, blockCommentStart, blockCommentEnd, pairs, blockDelimiters, stringDelimiters, escape);
	}

	/** This syntax, with one more pair of block delimiters */
	public LexicalSyntax withBlockDelimiters(String open, String close) {
		List<String[]> pairs = new ArrayList<>(blockDelimiters);
		pairs.add(new String[] { open, close });
		return new LexicalSyntax(lineComment, blockCommentStart, blockCommentEnd, alignmentDelimiters, pairs, stringDelimiters, escape);
	}

	/**
	 * This syntax, without any alignment: a row continuing a statement is always indented one level more, a row closing a parenthesis or
	 * a bracket too (a row closing a pair of block delimiters still goes back to the row of its opening)
	 */
	public LexicalSyntax withoutAlignment() {
		return new LexicalSyntax(lineComment, blockCommentStart, blockCommentEnd, Collections.emptyList(), blockDelimiters, stringDelimiters,
				escape);
	}

	/** This syntax, with other comments (any may be null) */
	public LexicalSyntax withComments(String lineComment, String blockCommentStart, String blockCommentEnd) {
		return new LexicalSyntax(lineComment, blockCommentStart, blockCommentEnd, alignmentDelimiters, blockDelimiters, stringDelimiters,
				escape);
	}

	/** This syntax, with other string literals */
	public LexicalSyntax withStrings(String stringDelimiters, Character escape) {
		return new LexicalSyntax(lineComment, blockCommentStart, blockCommentEnd, alignmentDelimiters, blockDelimiters, stringDelimiters,
				escape);
	}

	public String getLineComment() {
		return lineComment;
	}

	public String getBlockCommentStart() {
		return blockCommentStart;
	}

	public String getBlockCommentEnd() {
		return blockCommentEnd;
	}

	/** Pairs {open, close} */
	public List<String[]> getAlignmentDelimiters() {
		return alignmentDelimiters;
	}

	/** Pairs {open, close} */
	public List<String[]> getBlockDelimiters() {
		return blockDelimiters;
	}

	public String getStringDelimiters() {
		return stringDelimiters;
	}

	public Character getEscape() {
		return escape;
	}
}
