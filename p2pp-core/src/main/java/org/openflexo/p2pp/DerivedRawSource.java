/**
 * 
 * Copyright (c) 2019, Openflexo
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
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

import org.openflexo.p2pp.RawSource.RawSourceFragment;
import org.openflexo.p2pp.RawSource.RawSourcePosition;

/**
 * Represent a RawSource which stores evolution of a parsed code (a RawSource)
 * 
 * A {@link DerivedRawSource} is based on an initial {@link RawSourceFragment} (text initially parsed) on which we apply some
 * {@link Modification}
 * 
 * Result of initial fragment where modifications are applied may be obtained using {@link #getStringRepresentation()} method
 * 
 * 
 * @author sylvain
 * 
 */
public class DerivedRawSource {

	private static final Logger logger = Logger.getLogger(DerivedRawSource.class.getPackage().getName());

	private final RawSourceFragment sourceFragment;
	private final List<Modification> modifications;

	public static boolean DEBUG = false;

	public DerivedRawSource(RawSourceFragment sourceFragment) {
		this.sourceFragment = sourceFragment;
		modifications = new ArrayList<>();
	}

	public RawSourceFragment getSourceFragment() {
		return sourceFragment;
	}

	public void replace(RawSourceFragment fragment, String replacement) {
		if (fragment == null) {
			logger.warning("Unexpected null fragment");
			Thread.dumpStack();
			return;
		}
		if (!fragment.getRawText().equals(replacement)) {
			// System.out.println("On remplace " + fragment + " (values [" + fragment.getRawText() + "]) par " + replacement);
			modifications.add(new StringReplacement(fragment, replacement));
		}
	}

	public void replace(RawSourceFragment fragment, DerivedRawSource replacement) {
		if (!fragment.getRawText().equals(replacement)) {
			// System.out.println(toString() + " : On remplace " + fragment + " (values [" + fragment.getRawText() + "]) par " +
			// replacement);
			modifications.add(new DerivedRawSourceReplacement(fragment, replacement));
		}
	}

	public void insert(RawSourcePosition insertionPoint, String insertion) {
		// System.out.println("On insere a la position " + insertionPoint + " la valeur [" + insertion + "])");
		modifications.add(new StringInsertion(insertionPoint, insertion));
	}

	public void remove(RawSourceFragment fragment) {
		// System.out.println("On supprime " + fragment + " (values [" + fragment.getRawText() + "])");
		modifications.add(new StringDeletion(fragment));
	}

	public void debugStringRepresentation() {
		System.out.println("DEBUGGING DerivedRowSource " + sourceFragment);
		for (Modification m2 : modifications) {
			System.out.println(" > " + m2);
		}
	}

	/**
	 * This is the method used to get result of initial parsed fragment where all modifications are applied
	 * 
	 * @return
	 */
	public String getStringRepresentation() {

		// DEBUG = false;

		Collections.sort(modifications, new Comparator<Modification>() {
			@Override
			public int compare(Modification o1, Modification o2) {
				if (o1.getInitialFragment().getStartPosition().equals(o2.getInitialFragment().getStartPosition())) {
					return o1.getInitialFragment().getEndPosition().compareTo(o2.getInitialFragment().getEndPosition());
				}
				return o1.getInitialFragment().getStartPosition().compareTo(o2.getInitialFragment().getStartPosition());
			}
		});

		try {
			checkNoModificationsOverlapping();
		} catch (ModificationOverlapping e) {
			if (isStrict()) {
				throw new IllegalStateException(e.getMessage(), e);
			}
			logger.warning(e.getMessage());
		}

		if (modifications.size() == 0) {
			return getSourceFragment().getRawText();
		}

		if (DEBUG) {
			System.out.println("sourceFragment: " + getSourceFragment());
		}
		RawSourcePosition current = getSourceFragment().getStartPosition();
		StringBuffer sb = new StringBuffer();

		if (DEBUG) {
			System.out.println("DEBUGGING DerivedRowSource " + sourceFragment);
			for (Modification modification : modifications) {
				System.out.println(" > " + modification);
			}
			System.out.println("current=" + current);
		}

		for (Modification modification : modifications) {
			RawSourceFragment replacedFragment = modification.getInitialFragment();
			RawSourcePosition toPosition = replacedFragment.getStartPosition();
			// Backtracking on derive which may be not a good idea
			// TODO: investigate further is that case happens again
			// int derive = 0;
			if (current.isBefore(toPosition)) {
				RawSourceFragment prelude = getSourceFragment().getRawSource().makeFragment(current, toPosition);
				sb.append(prelude.getRawText());
			}
			else if (toPosition.isBefore(current)) {
				// Backtracking on derive which may be not a good idea
				// TODO: investigate further is that case happens again
				// derive = toPosition.getLengthTo(current);
				logger.warning("Weird case: " + getSourceFragment().getEndPosition() + " < " + current + " see logs for details");
				System.out.println("DEBUGGING DerivedRowSource " + sourceFragment);
				for (Modification m2 : modifications) {
					System.out.println(" > " + m2);
				}
				System.out.println("current=" + current);
			}
			if (modification instanceof StringReplacement) {
				sb.append(((StringReplacement) modification).getReplacement());
			}
			if (modification instanceof DerivedRawSourceReplacement) {
				sb.append(((DerivedRawSourceReplacement) modification).replacement.getStringRepresentation());
			}
			if (modification instanceof StringInsertion) {
				sb.append(((StringInsertion) modification).getInsertion());
			}
			if (modification instanceof StringDeletion) {
				// Do not append it !
			}
			current = replacedFragment.getEndPosition();
			// Backtracking on derive which may be not a good idea
			// TODO: investigate further is that case happens again
			/*try {
				if (derive > 0) {
					current = current.increment(derive);
				}
			} catch (ArrayIndexOutOfBoundsException e) {
				logger.warning("Detected derive in pretty-print which cannot be handled");
			}*/
			if (DEBUG) {
				System.out.println("current is now: " + current);
			}
		}
		if (getSourceFragment().getEndPosition().isBefore(current)) {
			logger.warning("Weird case: " + getSourceFragment().getEndPosition() + " < " + current + " see logs for details");
			System.out.println("DEBUGGING DerivedRowSource " + sourceFragment);
			for (Modification m2 : modifications) {
				System.out.println(" > " + m2);
			}
			System.out.println("current=" + current);
		}
		RawSourceFragment postlude = getSourceFragment().getRawSource().makeFragment(current, getSourceFragment().getEndPosition());
		sb.append(postlude.getRawText());

		if (DEBUG) {
			System.out.println("END DEBUGGING DerivedRowSource " + sourceFragment);
		}

		return sb.toString();

		// if (debug) {
		// System.out.println("currentLine=" + currentLine + " currentChar=" + currentChar);
		// }

		/*for (PrettyPrintableContents childObject : childrenObjects) {
			if (childObject instanceof ChildContents) {
				FMLObjectNode<?, ?> childNode = ((ChildContents) childObject).childNode;
				// System.out.println(
				// "> " + childNode.getClass().getSimpleName() + " from " + childNode.getStartLine() + ":" + childNode.getStartChar()
				// + "-" + childNode.getEndLine() + ":" + childNode.getEndChar() + " for " + childNode.getFMLObject());
				RawSourcePosition toPosition = childNode.getStartPosition();
		
				RawSourceFragment prelude = getRawSource().makeFragment(current, toPosition);
		
				// RawSourceFragment prelude = extract(currentLine, currentChar, toLine, toChar);
				if (debug) {
					System.out.println("Before handling " + childNode.getFMLObject() + " / Adding " + prelude + " value ["
							+ prelude.getRawText() + "]");
				}
				sb.append(prelude.getRawText());
		
				String updatedChildrenPP = childNode.updateFMLRepresentation(context.derive());
				if (debug) {
					System.out.println("Now consider " + getFMLObject() + " " + childNode.getLastParsedFragment() + " value ["
							+ updatedChildrenPP + "]");
				}
				sb.append(updatedChildrenPP);
		
				current = childNode.getEndPosition();
		
				if (debug) {
					System.out.println("AFTER adding children current=" + current);
				}
			}
		}
		
		System.out.println("current=" + current);
		System.out.println("getEndPosition()=" + getEndPosition());
		RawSourceFragment postlude = getRawSource().makeFragment(current, getEndPosition());
		
		if (debug) {
			System.out.println("At the end for " + getFMLObject() + " / Adding remaining " + postlude + ") value [" + postlude + "]");
		}
		sb.append(postlude.getRawText());
		
		if (debug) {
			System.out.println("<------------------------> DONE Pretty-Print for " + getClass().getSimpleName());
			System.out.println("RESULT: [" + sb.toString() + "]");
		}
		return sb.toString();*/

		// return sourceFragment.getRawText();
	}

	/**
	 * The system property that makes an overlap of modifications an error ({@link IllegalStateException}) instead of a warning: set by the
	 * test tasks (P2PP-F-3). Without it the text is still produced, with a warning naming the modifications.
	 */
	public static final String STRICT_PROPERTY = "p2pp.strict";

	public static boolean isStrict() {
		return Boolean.getBoolean(STRICT_PROPERTY);
	}

	/**
	 * Check that no two modifications overlap, the modifications being sorted by start then end position: a modification overlaps the
	 * previous one when it starts strictly before the end of it. An insertion at the start or at the end of a removed or replaced range does
	 * not overlap it, nor do two insertions at one position. An overlap brings deleted text back or writes a text twice: the derived text is
	 * wrong.
	 */
	public void checkNoModificationsOverlapping() throws ModificationOverlapping {
		for (int i = 1; i < modifications.size(); i++) {
			Modification previous = modifications.get(i - 1);
			Modification current = modifications.get(i);
			if (current.getInitialFragment().getStartPosition().isBefore(previous.getInitialFragment().getEndPosition())) {
				throw new ModificationOverlapping(previous, current);
			}
		}
	}

	@SuppressWarnings("serial")
	public class ModificationOverlapping extends Exception {

		public ModificationOverlapping(Modification previous, Modification current) {
			super("Overlapping modifications of " + getSourceFragment() + ": " + previous + " and " + current);
		}
	}

	public class Modification {

		private RawSourceFragment initialFragment;

		public Modification(RawSourceFragment initialFragment) {
			super();
			this.initialFragment = initialFragment;
		}

		public RawSourceFragment getInitialFragment() {
			return initialFragment;
		}
	}

	public class StringReplacement extends Modification {

		private String replacement;

		public StringReplacement(RawSourceFragment initialFragment, String replacement) {
			super(initialFragment);
			this.replacement = replacement;
		}

		public String getReplacement() {
			return replacement;
		}

		@Override
		public String toString() {
			return "StringReplacement " + getInitialFragment() + " with [" + getReplacement() + "]";
		}
	}

	public class DerivedRawSourceReplacement extends Modification {

		public DerivedRawSource replacement;

		public DerivedRawSourceReplacement(RawSourceFragment initialFragment, DerivedRawSource replacement) {
			super(initialFragment);
			this.replacement = replacement;
		}

		@Override
		public String toString() {
			return "DerivedRawSourceReplacement " + getInitialFragment() + " with DerivedRawSourceReplacement "
					+ getInitialFragment().getRawText() + " > " + replacement.getStringRepresentation();
		}

	}

	public class StringInsertion extends Modification {

		private String insertion;

		public StringInsertion(RawSourcePosition insertionPoint, String insertion) {
			super(insertionPoint.getOuterType().makeFragment(insertionPoint, insertionPoint));
			this.insertion = insertion;
		}

		public String getInsertion() {
			return insertion;
		}

		@Override
		public String toString() {
			return "StringInsertion " + getInitialFragment() + " with [" + getInsertion() + "]";
		}
	}

	public class StringDeletion extends Modification {

		public StringDeletion(RawSourceFragment initialFragment) {
			super(initialFragment);
		}

		@Override
		public String toString() {
			return "StringDeletion " + getInitialFragment();
		}
	}

}
