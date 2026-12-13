/**
 * 
 * Copyright (c) 2026, Openflexo
 * 
 * This file is part of FML-parser, a component of the software infrastructure 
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The text of a parsed list of children as one zone (P2PP-F-3): a start, then the items separated by gaps, then an end. Only texts here,
 * no node: {@link ChildrenContents} cuts the zone and gives the texts of the items.
 * <p>
 * A gap may hold only layout, comments and the separator of the list ({@link #isOnly}). Its comments are owned:
 * <ul>
 * <li>a comment at the end of the row of an item (a line comment, or a block comment closed on that row) belongs to that item
 * ({@link Segment#trailing});</li>
 * <li>the comment rows right above an item, with no blank row between them and the item, belong to it ({@link Segment#leading});</li>
 * <li>the rest (separator, layout, a comment separated from the items by a blank row) belongs to the position.</li>
 * </ul>
 * The zone is rebuilt in the order of the model: two items that stay neighbours keep the gap they had; otherwise the gap is made of the
 * separator and the layout of the list, with the comments the two items own; the comments of a removed item go with it.
 */
public final class ListZone {

	/**
	 * A comment that ends a row: a line comment, or one block comment closed on that row with nothing after it (not a run of comments and
	 * separators: in {@code red /* a *}{@code /, /* b *}{@code /} only the last comment ends the row)
	 */
	private static final Pattern TRAILING_COMMENT = Pattern.compile("[ \t]*(//.*|/\\*(?:(?!\\*/).)*\\*/[ \t]*)$");

	/** A block comment inside a row, and the spaces in front of it */
	private static final Pattern INLINE_BLOCK_COMMENT = Pattern.compile("[ \t]*/\\*.*?\\*/");

	private ListZone() {
	}

	/** Where a segment is in its zone */
	public enum Role {
		/** before the first item: what opens the list, the comments of the first item, its indentation */
		START,
		/** between two items */
		GAP,
		/** after the last item: what closes the list */
		END
	}

	/**
	 * The layout of a list, for the comments that move into a segment of one row: a line comment ends its row, so what follows it goes to
	 * the next row, with the indentation of what follows the list ({@link #endIndent}: the row of the list before a delimiter that closes
	 * it, one level more before what continues the statement) or of an item ({@link #itemIndent}, before the next item)
	 */
	public static final class Layout {
		final String endIndent;
		final String itemIndent;

		public Layout(String endIndent, String itemIndent) {
			this.endIndent = endIndent == null ? "" : endIndent;
			this.itemIndent = itemIndent == null ? "" : itemIndent;
		}
	}

	/**
	 * A segment of a zone (its start, a gap, its end), cut into rows: the first row (with the separator), the comment it ends with (owned by
	 * the item before), the rows in between (owned by the position), the comment rows right above the next item (owned by it), and the last
	 * row (the indentation of the next item, or what ends the zone). A zone with a block comment over several rows is not cut
	 * ({@link #hasMultiRowBlockComment}): the positional code updates its list.
	 */
	public static final class Segment {
		final Role role;
		final boolean multiRow;
		final String firstRow;
		final String trailing;
		final List<String> middle;
		final List<String> leading;
		final String lastRow;
		/** The row of the source ends right after this segment: a comment added at its end needs no line separator of its own */
		boolean rowEndsAfter;
		/**
		 * For a start that begins after the indentation of the row of the first item (its node starts with this list, P2PP-D-1): that
		 * indentation, given back to the item when comment rows are written in front of it
		 */
		String startsAfterIndentation;

		private Segment(Role role, boolean multiRow, String firstRow, String trailing, List<String> middle,
				List<String> leading, String lastRow) {
			this.role = role;
			this.multiRow = multiRow;
			this.firstRow = firstRow;
			this.trailing = trailing;
			this.middle = middle;
			this.leading = leading;
			this.lastRow = lastRow;
		}

		/** Cut a text of the given role: a start owns no trailing comment, an end no leading one */
		public static Segment parse(String text, Role role) {
			boolean ownsTrailing = role != Role.START;
			boolean ownsLeading = role != Role.END;
			String trailing = "";
			int firstBreak = text.indexOf('\n');
			String first = firstBreak < 0 ? text : text.substring(0, firstBreak);
			if (ownsTrailing && firstBreak >= 0) {
				Matcher m = TRAILING_COMMENT.matcher(first);
				if (m.find()) {
					trailing = first.substring(m.start());
					first = first.substring(0, m.start());
				}
			}
			String rest = firstBreak < 0 ? "" : text.substring(firstBreak);
			if (rest.isEmpty()) {
				return new Segment(role, false, text, "", Collections.emptyList(), Collections.emptyList(), "");
			}
			String[] rows = rest.substring(1).split("\n", -1);
			List<String> inner = new ArrayList<>();
			for (int i = 0; i < rows.length - 1; i++) {
				inner.add(rows[i]);
			}
			int split = ownsLeading ? leadingStart(inner) : inner.size();
			return new Segment(role, true, first, trailing, new ArrayList<>(inner.subList(0, split)),
					new ArrayList<>(inner.subList(split, inner.size())), rows[rows.length - 1]);
		}

		/**
		 * The index where the comment rows right above the next item start: line comments, block comments of one row, and block comments of
		 * several rows (from the row that opens them to the row that closes them); no blank row in between
		 */
		private static int leadingStart(List<String> inner) {
			int i = inner.size();
			while (i > 0) {
				String t = inner.get(i - 1).trim();
				if (t.startsWith("//") || (t.startsWith("/*") && t.endsWith("*/") && t.indexOf("*/") == t.length() - 2)) {
					i--;
				}
				else {
					break;
				}
			}
			return i;
		}

		/**
		 * The segment as a model of a new gap: its separator and its layout, without the comments of its first row (they belong to an item,
		 * or are written once at their place)
		 */
		Segment asTemplate() {
			String row = INLINE_BLOCK_COMMENT.matcher(firstRow).replaceAll("");
			return new Segment(role, multiRow, row, "", Collections.emptyList(), Collections.emptyList(), lastRow);
		}

		/** The text of the segment, verbatim */
		public String text() {
			return text(trailing, middle, leading, null);
		}

		/** The text of the segment with other owned comments, and the given rows of the position in between */
		public String text(String trailingComment, List<String> middleRows, List<String> leadingRows, Layout layout) {
			if (!multiRow) {
				return oneRowText(trailingComment, middleRows, leadingRows, layout);
			}
			List<String> rows = new ArrayList<>();
			rows.add(firstRow + trailingComment);
			rows.addAll(middleRows);
			rows.addAll(leadingRows);
			rows.add(lastRow);
			return String.join("\n", rows);
		}

		/**
		 * A segment of one row (the indentation in front of an item, a separator, what closes the list) that gets comments: the rows of
		 * comments go before it, each one ending its row; a comment of the item before ends its row, and what follows goes to the next row,
		 * indented as the layout says
		 */
		private String oneRowText(String trailingComment, List<String> middleRows, List<String> leadingRows, Layout layout) {
			if (middleRows.isEmpty() && leadingRows.isEmpty() && trailingComment.isEmpty()) {
				return firstRow;
			}
			StringBuilder sb = new StringBuilder();
			if (!trailingComment.isEmpty()) {
				if (role == Role.END) {
					// before what follows the list: "red // c" then "}" (or " <- ...") on the next row
					sb.append(trailingComment);
					if (rowEndsAfter && firstRow.trim().isEmpty()) {
						return sb.toString();
					}
					sb.append('\n').append(layout != null ? layout.endIndent : "").append(firstRow.replaceAll("^\\s+", ""));
					return sb.toString();
				}
				sb.append(firstRow.replaceAll("\\s+$", "")).append(trailingComment).append('\n');
				for (String row : middleRows) {
					sb.append(row).append('\n');
				}
				for (String row : leadingRows) {
					sb.append(row).append('\n');
				}
				return sb.append(layout != null ? layout.itemIndent : "").toString();
			}
			List<String> rows = new ArrayList<>(middleRows);
			rows.addAll(leadingRows);
			if (startsAfterIndentation != null) {
				// the item starts after the indentation of its row, outside the zone: the first row of comments takes its place, and the item
				// gets it back on its new row
				rows.set(0, rows.get(0).replaceAll("^\\s+", ""));
				return String.join("\n", rows) + "\n" + startsAfterIndentation + firstRow;
			}
			return String.join("\n", rows) + "\n" + firstRow;
		}
	}

	/**
	 * Tell if a text holds only layout, comments and the given separator (whose own spaces do not count): the gaps of a list hold nothing
	 * else when the list is contiguous. A text that holds a token of another item (an item of another list written between two items of this
	 * one) does not check.
	 */
	public static boolean isOnly(String text, String separator, LexicalSyntax syntax) {
		return significant(text, syntax).equals(significant(separator == null ? "" : separator, syntax));
	}

	/** Tell if a text holds a block comment that goes over several rows */
	public static boolean hasMultiRowBlockComment(String text, LexicalSyntax syntax) {
		if (syntax.getBlockCommentStart() == null) {
			return false;
		}
		int i = 0;
		while (i < text.length()) {
			if (syntax.getLineComment() != null && text.startsWith(syntax.getLineComment(), i)) {
				int end = text.indexOf('\n', i);
				i = end < 0 ? text.length() : end;
			}
			else if (text.startsWith(syntax.getBlockCommentStart(), i)) {
				int end = text.indexOf(syntax.getBlockCommentEnd(), i + syntax.getBlockCommentStart().length());
				String comment = end < 0 ? text.substring(i) : text.substring(i, end);
				if (comment.indexOf('\n') >= 0) {
					return true;
				}
				i = end < 0 ? text.length() : end + syntax.getBlockCommentEnd().length();
			}
			else {
				i++;
			}
		}
		return false;
	}

	/** The characters of a text that are neither layout nor comment */
	static String significant(String text, LexicalSyntax syntax) {
		StringBuilder sb = new StringBuilder();
		int i = 0;
		while (i < text.length()) {
			if (syntax.getLineComment() != null && text.startsWith(syntax.getLineComment(), i)) {
				int end = text.indexOf('\n', i);
				i = end < 0 ? text.length() : end;
			}
			else if (syntax.getBlockCommentStart() != null && text.startsWith(syntax.getBlockCommentStart(), i)) {
				int end = text.indexOf(syntax.getBlockCommentEnd(), i + syntax.getBlockCommentStart().length());
				i = end < 0 ? text.length() : end + syntax.getBlockCommentEnd().length();
			}
			else if (Character.isWhitespace(text.charAt(i))) {
				i++;
			}
			else {
				sb.append(text.charAt(i));
				i++;
			}
		}
		return sb.toString();
	}

	/** An item of the rebuilt zone: its index in the parsed list (-1 for a new item) and its text */
	public static final class Item {
		final int parsedIndex;
		final String text;

		public Item(int parsedIndex, String text) {
			this.parsedIndex = parsedIndex;
			this.text = text;
		}
	}

	/**
	 * The text of the zone rebuilt in the order of the model
	 * 
	 * @param start
	 *            the start of the zone, up to the first parsed item
	 * @param gaps
	 *            the gaps between the parsed items, in the order of the source (one less than the parsed items)
	 * @param end
	 *            the end of the zone, after the last parsed item
	 * @param items
	 *            the items of the model, in its order, each with its parsed index (-1 for a new one) and its text
	 * @param newGap
	 *            the gap written between two items when the list had no gap to take one from (a single parsed item)
	 */
	public static String rebuild(Segment start, List<Segment> gaps, Segment end, List<Item> items, Segment newGap, Layout layout) {
		int parsedCount = gaps.size() + 1;
		// the comments each parsed item owns
		String[] trailing = new String[parsedCount];
		List<List<String>> leading = new ArrayList<>();
		for (int i = 0; i < parsedCount; i++) {
			trailing[i] = i < gaps.size() ? gaps.get(i).trailing : end.trailing;
			leading.add(i == 0 ? start.leading : gaps.get(i - 1).leading);
		}
		StringBuilder sb = new StringBuilder();
		Item first = items.get(0);
		// the start: verbatim when its item stays first, else with the comments of the new first item
		if (first.parsedIndex == 0) {
			sb.append(start.text());
		}
		else {
			sb.append(start.text(start.trailing, start.middle, first.parsedIndex > 0 ? leading.get(first.parsedIndex) : Collections.emptyList(),
					layout));
		}
		boolean[] reused = new boolean[gaps.size()];
		List<String> leftOver = new ArrayList<>();
		for (int k = 0; k < items.size(); k++) {
			Item item = items.get(k);
			sb.append(item.text);
			if (k == items.size() - 1) {
				break;
			}
			Item next = items.get(k + 1);
			if (item.parsedIndex >= 0 && next.parsedIndex == item.parsedIndex + 1) {
				// still neighbours: the gap they had
				sb.append(gaps.get(item.parsedIndex).text());
				reused[item.parsedIndex] = true;
			}
			else {
				// the gap of the same index, when no pair of neighbours keeps it, with the comments of its position (written once, at their
				// place); otherwise a gap of the list without its comments, as a model
				Segment template = k < gaps.size() && !reusedSomewhere(k, items) ? gaps.get(k)
						: (gaps.isEmpty() ? newGap : gaps.get(Math.min(k, gaps.size() - 1))).asTemplate();
				sb.append(template.text(item.parsedIndex >= 0 ? trailing[item.parsedIndex] : "", positionRows(gaps, k, items),
						next.parsedIndex >= 0 ? leading.get(next.parsedIndex) : Collections.emptyList(), layout));
			}
		}
		// the rows of the position of the gaps that are neither reused nor taken by a gap of the same index go before the end
		for (int i = 0; i < gaps.size(); i++) {
			if (!reused[i] && !takenAtSameIndex(i, items)) {
				leftOver.addAll(gaps.get(i).middle);
			}
		}
		Item last = items.get(items.size() - 1);
		List<String> endMiddle = new ArrayList<>(leftOver);
		endMiddle.addAll(end.middle);
		if (last.parsedIndex == parsedCount - 1 && leftOver.isEmpty()) {
			sb.append(end.text());
		}
		else {
			sb.append(end.text(last.parsedIndex >= 0 ? trailing[last.parsedIndex] : "", endMiddle, end.leading, layout));
		}
		return sb.toString();
	}

	/** The rows of the position a written gap of index k takes: those of the gap of the same index, when that gap is not reused */
	private static List<String> positionRows(List<Segment> gaps, int k, List<Item> items) {
		if (k < gaps.size() && !reusedSomewhere(k, items)) {
			return gaps.get(k).middle;
		}
		return Collections.emptyList();
	}

	private static boolean reusedSomewhere(int gapIndex, List<Item> items) {
		for (int k = 0; k + 1 < items.size(); k++) {
			if (items.get(k).parsedIndex == gapIndex && items.get(k + 1).parsedIndex == gapIndex + 1) {
				return true;
			}
		}
		return false;
	}

	/** The gap of that index is written (not reused) between two items of the rebuilt list, and takes the rows of its position */
	private static boolean takenAtSameIndex(int gapIndex, List<Item> items) {
		if (gapIndex + 1 >= items.size()) {
			return false;
		}
		Item item = items.get(gapIndex);
		Item next = items.get(gapIndex + 1);
		return !(item.parsedIndex >= 0 && next.parsedIndex == item.parsedIndex + 1);
	}
}
