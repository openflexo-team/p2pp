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
	 * The first departure of a text from the canonical layout of Mini, or null: comments aside, one tab per level of braces in front of
	 * a row (one less for a row starting with a closing brace), single spaces, no trailing space or tab. The braces of initial values
	 * written on one row ({@code = {a, b}}) are not a level; the text between them is checked like the rest.
	 */
	public static String violation(String text) {
		String code = INLINE_VALUES.matcher(BLOCK_COMMENT.matcher(LINE_COMMENT.matcher(text).replaceAll("")).replaceAll("")).replaceAll(" = ($1)");
		int depth = 0;
		int rowNumber = 0;
		for (String row : code.split("\n", -1)) {
			rowNumber++;
			if (row.trim().isEmpty()) {
				continue;
			}
			if (row.chars().filter(ch -> ch == '{' || ch == '}').count() > 1) {
				return "row " + rowNumber + " has several braces: [" + row.replace("\t", "→") + "]";
			}
			int expected = row.trim().startsWith("}") ? depth - 1 : depth;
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
			for (char ch : content.toCharArray()) {
				if (ch == '{') {
					depth++;
				}
				else if (ch == '}') {
					depth--;
				}
			}
		}
		return null;
	}
}
