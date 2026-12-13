package org.openflexo.p2pp.mini;

import java.util.regex.Pattern;

/**
 * The canonical layout of Mini, which the edit matrix checks the derived text against.
 */
public final class MiniLayout {

	private static final Pattern LINE_COMMENT = Pattern.compile("[ \t]*//[^\n]*");
	private static final Pattern BLOCK_COMMENT = Pattern.compile("[ \t]*/\\*.*?\\*/", Pattern.DOTALL);
	/** The initial values of a field written on one row, {@code = {a, b}}: their braces are no level of the layout */
	private static final Pattern INLINE_VALUES = Pattern.compile(" = \\{([^{}\n]*)\\}");

	private MiniLayout() {
	}

	/**
	 * The first departure of a text from the canonical layout of Mini, or null: comments aside, one tab per level of block braces in
	 * front of a row (one less for a row starting with a closing brace), single spaces, no trailing space or tab. A statement written over
	 * several rows (a row not ending with {@code ;}, a block brace, or an annotation) has its following rows one level more than its
	 * first one, except a row starting with the closing of initial values, a parenthesis or a bracket opened in the statement, at the
	 * level of the first one (P2PP-D-22). The braces of initial values ({@code = {}) are not a level of blocks; written on one row ({@code = {a, b}}), the
	 * text between them is checked like the rest.
	 */
	public static String violation(String text) {
		String code = INLINE_VALUES.matcher(BLOCK_COMMENT.matcher(LINE_COMMENT.matcher(text).replaceAll("")).replaceAll("")).replaceAll(" = ($1)");
		int depth = 0;
		int rowNumber = 0;
		// inside a statement written over several rows: the level of its first row, and the braces of initial values, parentheses and
		// brackets it left open
		boolean inStatement = false;
		int statementDepth = 0;
		int openValues = 0;
		for (String row : code.split("\n", -1)) {
			rowNumber++;
			if (row.trim().isEmpty()) {
				continue;
			}
			if (row.chars().filter(ch -> ch == '{' || ch == '}').count() > 1) {
				return "row " + rowNumber + " has several braces: [" + row.replace("\t", "→") + "]";
			}
			String trimmed = row.trim();
			int expected;
			if (inStatement) {
				boolean closes = trimmed.startsWith("}") || trimmed.startsWith(")") || trimmed.startsWith("]");
				expected = closes && openValues > 0 ? statementDepth : statementDepth + 1;
			}
			else {
				expected = trimmed.startsWith("}") ? depth - 1 : depth;
				statementDepth = expected;
			}
			int tabs = 0;
			while (tabs < row.length() && row.charAt(tabs) == '\t') {
				tabs++;
			}
			String content = row.substring(tabs);
			if (tabs != expected || Character.isWhitespace(content.charAt(0))) {
				return "row " + rowNumber + " has "
						+ (Character.isWhitespace(content.charAt(0)) ? "other indentation" : tabs + " tabs, " + expected + " expected") + ": ["
						+ row.replace("\t", "→") + "]";
			}
			if (content.contains("  ") || content.endsWith(" ") || content.endsWith("\t")) {
				return "row " + rowNumber + " has a double or a trailing space: [" + row.replace("\t", "→") + "]";
			}
			// a brace ending its row opens a block, unless it opens initial values
			boolean opensBlock = trimmed.endsWith("{") && !trimmed.endsWith("= {");
			for (char ch : content.toCharArray()) {
				if (ch == '{') {
					if (opensBlock) {
						depth++;
					}
					else {
						openValues++;
					}
				}
				else if (ch == '(' || ch == '[') {
					openValues++;
				}
				else if (ch == ')' || ch == ']') {
					openValues = Math.max(0, openValues - 1);
				}
				else if (ch == '}') {
					if (openValues > 0) {
						openValues--;
					}
					else {
						depth--;
					}
				}
			}
			boolean ends = trimmed.endsWith(";") || opensBlock || trimmed.startsWith("@") || trimmed.equals("}") && openValues == 0;
			inStatement = !ends;
			if (ends) {
				openValues = 0;
			}
		}
		return null;
	}
}
