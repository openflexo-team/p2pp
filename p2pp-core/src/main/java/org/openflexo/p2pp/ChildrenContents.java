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
import java.util.function.Supplier;
import java.util.logging.Logger;

import org.openflexo.connie.type.TypeUtils;
import org.openflexo.p2pp.PrettyPrintContext.Indentation;
import org.openflexo.p2pp.RawSource.RawSourceFragment;
import org.openflexo.p2pp.RawSource.RawSourcePosition;
import org.openflexo.toolbox.StringUtils;

/**
 * Specification of the pretty-print of a collection of children objects
 * 
 * @author sylvain
 *
 * @param <PN>
 *            Type of AST node of parent
 * @param <PT>
 *            General type of pretty-printable parent object
 * @param <CN>
 *            Type of AST nodes referenced by this {@link ChildrenContents}
 * @param <CT>
 *            Type of children objects beeing handled in this {@link ChildrenContents}
 */
public class ChildrenContents<PN, PT, CN, CT> extends PrettyPrintableContents<PN, PT> {

	private static final Logger logger = Logger.getLogger(ChildrenContents.class.getPackage().getName());

	private final String preludeForFirstItem;
	private final String postludeForLastItem;

	private Supplier<List<? extends CT>> childrenObjectsSupplier;

	private ArrayList<P2PPNode<CN, CT>> lastParsedNodes;
	private List<P2PPNode<CN, CT>> childrenNodes;

	public ChildrenContents(P2PPNode<PN, PT> parentNode, String prelude, Supplier<List<? extends CT>> childrenObjects, String postlude,
			Indentation indentation, Class<CT> objectType) {
		this(parentNode, null, prelude, childrenObjects, postlude, null, indentation, objectType);
	}

	@SuppressWarnings("unchecked")
	public ChildrenContents(P2PPNode<PN, PT> parentNode, String preludeForFirstItem, String prelude,
			Supplier<List<? extends CT>> childrenObjects, String postlude, String postludeForLastItem, Indentation indentation,
			Class<CT> objectType) {
		super(parentNode, prelude, postlude, indentation);
		this.preludeForFirstItem = preludeForFirstItem;
		this.postludeForLastItem = postludeForLastItem;

		childrenObjectsSupplier = childrenObjects;

		// System.out.println("Tous les children: " + parentNode.getChildren());
		// System.out.println("Type: " + objectType);
		// The children of the parent node that belong to this list; replaced, when the pretty-print is prepared, by the parsed ones in the
		// order of the source (attachParsedNodes). Two lists of the same type in one node must not share their children (P2PP-D-19)
		List<? extends CT> objects = childrenObjects.get();
		lastParsedNodes = new ArrayList<>();
		for (P2PPNode<?, ?> objectNode : parentNode.getChildren()) {
			if (TypeUtils.isOfType(objectNode.getModelObject(), objectType)
					&& (objects == null || objects.contains(objectNode.getModelObject()))) {
				lastParsedNodes.add((P2PPNode<CN, CT>) objectNode);
			}
		}

	}

	public P2PPNode<PN, PT> getParentNode() {
		return getNode();
	}

	/** The separator written before the first item instead of the prelude, null when it is the prelude */
	public String getPreludeForFirstItem() {
		return preludeForFirstItem;
	}

	/** The separator written after the last item instead of the postlude, null when it is the postlude */
	public String getPostludeForLastItem() {
		return postludeForLastItem;
	}

	public List<P2PPNode<CN, CT>> getChildrenNodes() {
		return childrenNodes;
	}

	@Override
	public String getNormalizedPrettyPrint(PrettyPrintContext context) {
		StringBuffer sb = new StringBuffer();

		List<? extends CT> allObjects = childrenObjectsSupplier.get();

		if (allObjects == null) {
			return "";
		}

		for (int i = 0; i < allObjects.size(); i++) {
			CT childObject = allObjects.get(i);
			String applicablePrelude = getPrelude();
			if (i == 0 && preludeForFirstItem != null) {
				applicablePrelude = preludeForFirstItem;
			}
			String applicablePostlude = getPostlude();
			if (i == allObjects.size() - 1 && postludeForLastItem != null) {
				applicablePostlude = postludeForLastItem;
			}
			P2PPNode<?, CT> childNode = getParentNode().getObjectNode(childObject);
			if (childNode == null) {
				childNode = getParentNode().makeObjectNode(childObject);
				if (childNode == null) {
					logger.severe("Cannot make node for " + childObject);
					Thread.dumpStack();
				}
				else {
					getParentNode().addToChildren(childNode);
				}
			}
			if (childNode != null) {
				childNode.setRegisteredForContents(this);
				String childPrettyPrint = childNode.getNormalizedTextualRepresentation(context.derive(getIndentation()));
				if (StringUtils.isNotEmpty(childPrettyPrint)) {
					if (StringUtils.isNotEmpty(applicablePrelude)) {
						sb.append(applicablePrelude);
					}
					sb.append(childPrettyPrint);
					if (StringUtils.isNotEmpty(applicablePostlude)) {
						sb.append(applicablePostlude);
					}
				}
			}
		}

		return sb.toString();
	}

	/**
	 * Override {@link #getInsertionPoint()} by looking up last parsed nodes
	 */
	@Override
	public RawSourcePosition getInsertionPoint() {
		// System.out.println("lastParsedNodes=" + lastParsedNodes);
		if (lastParsedNodes.size() > 0) {
			P2PPNode<CN, CT> lastNode = lastParsedNodes.get(lastParsedNodes.size() - 1);
			if (lastNode.getPostlude() != null) {
				return lastNode.getPostlude().getEndPosition();
			}
			else {
				return lastNode.getLastParsedFragment().getEndPosition();
			}
		}
		return super.getInsertionPoint();
	}

	private boolean DEBUG = false;

	@Override
	public void updatePrettyPrint(DerivedRawSource derivedRawSource, PrettyPrintContext context) {

		super.updatePrettyPrint(derivedRawSource, context);

		// System.out.println("Children: " + parentNode.getChildren());
		// System.out.println("Type: " + objectType);
		List<P2PPNode<?, CT>> nodesToBeRemoved = new ArrayList<>();
		for (P2PPNode<?, CT> lastParsedNode : lastParsedNodes) {
			if (lastParsedNode.getRegisteredForContents() == this) {
				nodesToBeRemoved.add(lastParsedNode);
			}
		}

		RawSourcePosition insertionPoint = getInsertionPoint(); // defaultInsertionPoint;
		RawSourcePosition insertionPointAfterPostlude = getInsertionPoint(); // defaultInsertionPoint;

		PrettyPrintContext derivedContext = context.derive(getIndentation());

		List<? extends CT> childrenObjectsList = childrenObjectsSupplier.get();

		if (DEBUG) {
			System.out.println("Handling children: " + childrenObjectsList);
			System.out.println("insertionPoint=" + insertionPoint);
			System.out.println("PARENT insertionPoint=" + getParentNode().getDefaultInsertionPoint());
		}

		// The nodes of the children, in the order of the model (the nodes of new children are made now)
		List<P2PPNode<?, CT>> nodesInModelOrder = new ArrayList<>();
		for (CT childObject : childrenObjectsList) {
			P2PPNode<?, CT> childNode = getParentNode().getObjectNode(childObject);
			if (childNode == null) {
				childNode = getParentNode().makeObjectNode(childObject);
				if (childNode == null) {
					System.err.println("Cannot make P2PPNode for " + childObject + " in " + getParentNode());
				}
				getParentNode().addToChildren(childNode);
			}
			childNode.setRegisteredForContents(this);
			nodesInModelOrder.add(childNode);
		}

		// A contiguous list with parsed items is updated as one zone (P2PP-F-3); the positional code below handles the others
		if (updateAsZone(derivedRawSource, context, derivedContext, nodesInModelOrder)) {
			for (P2PPNode<?, CT> node : nodesInModelOrder) {
				nodesToBeRemoved.remove(node);
			}
			return;
		}

		// The parsed nodes that stay: a parsed node is replaced in its place ("slot") in the source by the node that has taken it in the
		// model. Without reordering, the node of each slot is the one that was parsed there
		List<P2PPNode<?, CT>> parsedInModelOrder = new ArrayList<>();
		for (P2PPNode<?, CT> node : nodesInModelOrder) {
			if (lastParsedNodes.contains(node)) {
				parsedInModelOrder.add(node);
			}
		}
		List<P2PPNode<?, CT>> slots = new ArrayList<>();
		for (P2PPNode<CN, CT> node : lastParsedNodes) {
			if (parsedInModelOrder.contains(node)) {
				slots.add(node);
			}
		}
		int parsedIndex = 0;
		String indentString = isRowStyle() ? computeIndentString(slots, derivedContext) : null;

		// New children before the first parsed one: they go before it, not after the last parsed one
		int firstParsed = 0;
		while (firstParsed < nodesInModelOrder.size() && !lastParsedNodes.contains(nodesInModelOrder.get(firstParsed))) {
			firstParsed++;
		}
		int start = 0;
		if (!slots.isEmpty() && firstParsed > 0) {
			insertBeforeFirstParsed(derivedRawSource, derivedContext, indentString, nodesInModelOrder.subList(0, firstParsed), slots.get(0));
			start = firstParsed;
		}

		// New children after the last parsed one (in the order of the model), when the list ends with a postlude of its own ("\n\n"
		// after the last import, "}"...): they all go, in their order, at the end of the fragment of the last slot that stays (its slot
		// may hold another parsed child, moved), each one after the separator of the others, before the postlude for last item.
		// Inserted one by one, the first ones went after that postlude and the last one before it, in reverse order (P2PP-D-15).
		// When the last parsed children are removed in the same update, the separator that followed the last slot and the prelude of
		// the removed last child go too (see the removal of the last child below), and the postlude for last item stays (P2PP-D-16).
		// The insertion point is never inside a removed range: a deletion that overlaps an insertion brings the deleted text back
		P2PPNode<?, CT> lastSlot = slots.isEmpty() ? null : slots.get(slots.size() - 1);
		int tailStart = Integer.MAX_VALUE;
		RawSourcePosition tailPosition = null;
		if (lastSlot != null && postludeForLastItem != null && lastSlot.getLastParsedFragment() != null) {
			tailStart = nodesInModelOrder.indexOf(parsedInModelOrder.get(parsedInModelOrder.size() - 1)) + 1;
			tailPosition = lastSlot.getLastParsedFragment().getEndPosition();
		}
		StringBuilder tail = new StringBuilder();

		for (int i = start; i < childrenObjectsList.size(); i++) {
			boolean isFirst = (i == 0);
			boolean isLast = (i == childrenObjectsList.size() - 1);
			if (DEBUG) {
				System.out.println("*** Handling " + childrenObjectsList.get(i));
				System.out.println("insertionPoint=" + insertionPoint);
			}
			P2PPNode<?, CT> childNode = nodesInModelOrder.get(i);
			if (i >= tailStart) {
				// After the last parsed child: gathered, inserted once after the loop
				tail.append(getPostlude() != null ? getPostlude() : "").append(getPrelude() != null ? getPrelude() : "")
						.append(newChildText(childNode, derivedContext, indentString, tailPosition));
				if (DEBUG)
					System.out.println("Case 6: appending after the last parsed child [" + tail + "]");
			}
			else if (!lastParsedNodes.contains(childNode)) {
				// In this case manage insertion
				// KNOWN ISSUE: with no parsed sibling, the insertion point is the start of the parent node, i.e. AFTER its indentation.
				// A child inserted in front of an indented node leaves that node at column 0 - see "Inserting a child in front of an
				// indented node" in KNOWN_DEFECTS.md, at the root of the repository.

				boolean handleSpecificPrelude = false;
				boolean handleSpecificPostlude = false;
				String applicablePrelude = getPrelude();
				if (isFirst && preludeForFirstItem != null) {
					applicablePrelude = preludeForFirstItem;
					handleSpecificPrelude = true;
				}
				String applicablePostlude = getPostlude();
				if (isLast && postludeForLastItem != null) {
					applicablePostlude = postludeForLastItem;
					handleSpecificPostlude = true;
				}

				if (handleSpecificPrelude) {
					if (handleSpecificPostlude) {
						String insertThis = applicablePrelude + newChildText(childNode, derivedContext, indentString, insertionPoint) + applicablePostlude;
						if (DEBUG)
							System.out.println("Case 1: Inserting in " + insertionPoint + " value=[" + insertThis + "]");
						derivedRawSource.insert(insertionPoint, keepLineIndentation(insertionPoint, insertThis));
					}
					else {
						String insertThis = applicablePrelude + newChildText(childNode, derivedContext, indentString, insertionPoint) + applicablePostlude;
						if (DEBUG)
							System.out.println("Case 2: Inserting in " + insertionPoint + " value=[" + insertThis + "]");
						derivedRawSource.insert(insertionPoint, keepLineIndentation(insertionPoint, insertThis));
					}
				}
				else {
					if (handleSpecificPostlude) {
						// We have a special postlude for last item and this is the last item
						String insertThis = "";
						RawSourcePosition insertThisAt = insertionPoint;
						if (i > 0) {
							CT previousObject = childrenObjectsList.get(i - 1);
							P2PPNode<?, CT> previousObjectNode = getParentNode().getObjectNode(previousObject);
							if (lastParsedNodes.contains(previousObjectNode)) {
								boolean previousWasLastParsed = lastParsedNodes.get(lastParsedNodes.size() - 1) == previousObjectNode;
								if (!previousWasLastParsed && previousObjectNode.getPostlude() != null) {
									// Previous node was not the last one when parsed: its postlude (the separator) is already there, insert
									// after it. Adding the postlude again would duplicate the separator ("A;" + ";B"), and the original
									// separator would end up after the inserted node. When it was the last one, its postlude is the
									// postlude for last item (e.g. "}"), and the insertion must stay before it
									insertThisAt = insertionPointAfterPostlude;
								}
								else {
									// In this case, previous node hasn't appened postlude, so do it first
									insertThis = (getPostlude() != null ? getPostlude() : "");
								}
							}
						}
						insertThis = insertThis + applicablePrelude + newChildText(childNode, derivedContext, indentString, insertThisAt)
								+ (lastParsedNodes.size() > 0 ? "" : applicablePostlude);
						if (DEBUG)
							System.out.println("Case 3: Inserting in " + insertThisAt + " value=[" + insertThis + "]");
						derivedRawSource.insert(insertThisAt, keepLineIndentation(insertThisAt, insertThis));
					}
					else {
						String insertThis = applicablePrelude + newChildText(childNode, derivedContext, indentString, insertionPointAfterPostlude)
								+ applicablePostlude;
						if (DEBUG)
							System.out.println("Case 4: Inserting in " + insertionPoint + " value=[" + insertThis + "]");
						derivedRawSource.insert(insertionPointAfterPostlude, keepLineIndentation(insertionPointAfterPostlude, insertThis));
					}
				}

			}
			else {
				// OK, this is an update: the node replaces the one that was parsed in this place
				P2PPNode<?, CT> slot = slots.get(parsedIndex++);
				if (DEBUG)
					System.out.println("Case 5: Replacing contents value=[" + childNode.getTextualRepresentation(context) + "]");
				derivedRawSource.replace(slot.getLastParsedFragment(), childNode.getTextualRepresentation(context));
				insertionPoint = slot.getLastParsedFragment().getEndPosition();
				insertionPointAfterPostlude = slot.getLastParsedFragment().getEndPosition();
				if (slot.getPostlude() != null) {
					insertionPointAfterPostlude = slot.getPostlude().getEndPosition();
				}
			}

			// Marks the node beeing handled
			nodesToBeRemoved.remove(childNode);
		}
		if (tail.length() > 0) {
			derivedRawSource.insert(tailPosition, keepLineIndentation(tailPosition, tail.toString()));
		}
		// New children take the place of the removed last parsed child(ren): see below
		boolean tailReplacesRemovedLast = tail.length() > 0 && lastParsedNodes.get(lastParsedNodes.size() - 1) != lastSlot;
		for (int i = 0; i < start; i++) {
			nodesToBeRemoved.remove(nodesInModelOrder.get(i));
		}

		for (P2PPNode<?, CT> removedNode : nodesToBeRemoved) {
			boolean wasFirst = (lastParsedNodes.get(0) == removedNode);
			boolean wasLast = (lastParsedNodes.get(lastParsedNodes.size() - 1) == removedNode);
			// boolean isFirst = (childrenObjectsList.get(0) == removedNode.getModelObject());
			// boolean isLast = (childrenObjectsList.get(childrenObjectsList.size() - 1) == removedNode.getModelObject());
			RawSourcePosition startPosition = removedNode.getLastParsedFragment().getStartPosition();
			RawSourcePosition endPosition = removedNode.getLastParsedFragment().getEndPosition();
			if (wasFirst && wasLast) {
				if (removedNode.getPrelude() != null) {
					startPosition = removedNode.getPrelude().getStartPosition();
				}
				if (removedNode.getPostlude() != null) {
					endPosition = removedNode.getPostlude().getEndPosition();
				}
				removeChild(derivedRawSource, startPosition, endPosition);
			}
			else if (wasFirst) {
				// The first item has a prelude of its own, other than the one of the others (even an empty one: "" for "(a, b)"): the item
				// that becomes the first one takes it, so the prelude it had as a following item goes
				if (preludeForFirstItem != null && !preludeForFirstItem.equals(getPrelude()) && childrenObjectsList.size() > 0) {
					removeChild(derivedRawSource, startPosition, endPosition);
					P2PPNode<?, CT> newFirstNode = getParentNode().getObjectNode(childrenObjectsList.get(0));
					if (newFirstNode.getPrelude() != null) {
						derivedRawSource.remove(newFirstNode.getPrelude());
					}
				}
				else {
					if (removedNode.getPrelude() != null) {
						startPosition = removedNode.getPrelude().getStartPosition();
					}
					if (removedNode.getPostlude() != null) {
						endPosition = removedNode.getPostlude().getEndPosition();
					}
					removeChild(derivedRawSource, startPosition, endPosition);
				}
			}
			else if (wasLast) {
				// Same for the last item, whose postlude is not the one of the others ("" for "a; b; c")
				if (postludeForLastItem != null && !postludeForLastItem.equals(getPostlude()) && childrenObjectsList.size() > 0) {
					if (tailReplacesRemovedLast) {
						// New children were inserted at the end of the last slot that stays, each one after its separator: the separator
						// that followed that slot goes, and so does the prelude of the removed child (the indentation of its row, a ", ")
						// which no other child follows any more; its postlude for last item stays, after the new children (P2PP-D-16)
						if (removedNode.getPrelude() != null) {
							startPosition = removedNode.getPrelude().getStartPosition();
						}
						removeChild(derivedRawSource, startPosition, endPosition);
						if (lastSlot.getPostlude() != null) {
							derivedRawSource.remove(lastSlot.getPostlude());
						}
					}
					else {
						// The separator between the new last child and the removed one is the postlude of the first (removed below) or the
						// prelude of the second (", " in "{a, b, c}"), which goes with it (P2PP-D-17)
						if (isSeparatorOrIndentation(removedNode.getPrelude())) {
							startPosition = removedNode.getPrelude().getStartPosition();
						}
						removeChild(derivedRawSource, startPosition, endPosition);
						P2PPNode<?, CT> newLastNode = getParentNode().getObjectNode(childrenObjectsList.get(childrenObjectsList.size() - 1));
						if (newLastNode.getPostlude() != null) {
							derivedRawSource.remove(newLastNode.getPostlude());
						}
					}
				}
				else {
					if (removedNode.getPrelude() != null) {
						startPosition = removedNode.getPrelude().getStartPosition();
					}
					if (removedNode.getPostlude() != null) {
						endPosition = removedNode.getPostlude().getEndPosition();
					}
					removeChild(derivedRawSource, startPosition, endPosition);
				}
			}
			else {
				if (removedNode.getPrelude() != null) {
					startPosition = removedNode.getPrelude().getStartPosition();
				}
				if (removedNode.getPostlude() != null) {
					endPosition = removedNode.getPostlude().getEndPosition();
				}
				removeChild(derivedRawSource, startPosition, endPosition);
			}

		}

		// Update parent default insertion point
		// getParentNode().setInsertionPoint(insertionPointAfterPostlude, this);
	}

	/**
	 * Where a contents that follows this list is inserted: the insertion point of the list, which is the start of the row after its last
	 * child when each child is on a row of its own, moved after the indentation of that row (the contents that follows is the first token of
	 * the row, which keeps its indentation).
	 */
	RawSourcePosition insertionPointForFollowingContents() {
		RawSourcePosition position = getInsertionPoint();
		if (position != null && isRowStyle() && position.getPos() == 0 && !lastParsedNodes.isEmpty()) {
			return position.increment(leadingWhitespaceLength(position));
		}
		return position;
	}

	/**
	 * Remove a child, with its prelude and postlude. When the first of them lies before the fragment of the parent (the indentation of the
	 * row, where the parent starts with this child), the removal starts at the parent: the indentation stays, and the indentation of the
	 * row that follows, now the first one of the parent, goes.
	 */

	/**
	 * Update the list as one zone (P2PP-F-3): from the start of its first parsed item (its prelude) to the end of its last one (its
	 * postlude), cut into segments by {@link ListZone}. Not done, and false returned, when the list has no parsed item, or when it is not
	 * contiguous (a gap holds more than layout, comments and the separator: an item of another list written between two items of this one),
	 * which the positional code handles.
	 * <ul>
	 * <li>the items in the order of the source: each one replaced by its own text, nothing else changes;</li>
	 * <li>no item left: the zone goes;</li>
	 * <li>otherwise: the zone rebuilt in the order of the model, as one modification.</li>
	 * </ul>
	 */
	private boolean updateAsZone(DerivedRawSource derivedRawSource, PrettyPrintContext context, PrettyPrintContext derivedContext,
			List<P2PPNode<?, CT>> nodesInModelOrder) {
		List<P2PPNode<CN, CT>> parsed = lastParsedNodes;
		if (parsed.isEmpty()) {
			return false;
		}
		for (P2PPNode<CN, CT> node : parsed) {
			if (node.getLastParsedFragment() == null) {
				return false;
			}
		}
		P2PPNode<CN, CT> first = parsed.get(0);
		P2PPNode<CN, CT> last = parsed.get(parsed.size() - 1);
		RawSource raw = first.getLastParsedFragment().getStartPosition().getOuterType();
		RawSourcePosition unclampedStart = first.getPrelude() != null ? first.getPrelude().getStartPosition()
				: first.getLastParsedFragment().getStartPosition();
		RawSourcePosition zoneStart = clampToParent(unclampedStart);
		RawSourcePosition zoneEnd = last.getPostlude() != null ? last.getPostlude().getEndPosition() : last.getLastParsedFragment().getEndPosition();
		if (first.getLastParsedFragment().getStartPosition().isBefore(zoneStart)) {
			return false;
		}
		// A start clamped to the parent node (its node starts with this list, P2PP-D-1) begins after the indentation of the row of the first
		// item: given back to it when comment rows are written in front of it
		String clampedIndentation = !zoneStart.equals(unclampedStart) ? sourceIndentation(zoneStart) : null;

		P2PPNode<?, ?> root = getParentNode();
		while (root.getParent() != null) {
			root = root.getParent();
		}
		LexicalSyntax syntax = root.getLexicalSyntax();
		String prelude = getPrelude() != null ? getPrelude() : "";
		String postlude = getPostlude() != null ? getPostlude() : "";
		String startText = raw.makeFragment(zoneStart, first.getLastParsedFragment().getStartPosition()).getRawText();
		String endText = raw.makeFragment(last.getLastParsedFragment().getEndPosition(), zoneEnd).getRawText();
		boolean contiguous = ListZone.isOnly(startText, preludeForFirstItem != null ? preludeForFirstItem : prelude, syntax)
				&& ListZone.isOnly(endText, postludeForLastItem != null ? postludeForLastItem : postlude, syntax);
		List<String> gapTexts = new ArrayList<>();
		for (int i = 0; contiguous && i + 1 < parsed.size(); i++) {
			String gap = raw.makeFragment(parsed.get(i).getLastParsedFragment().getEndPosition(),
					parsed.get(i + 1).getLastParsedFragment().getStartPosition()).getRawText();
			contiguous = ListZone.isOnly(gap, postlude + prelude, syntax);
			gapTexts.add(gap);
		}
		// a block comment over several rows in the zone: kept to the positional code (its owner across rows is not decided, P2PP-F-3)
		boolean multiRowComment = ListZone.hasMultiRowBlockComment(startText, syntax) || ListZone.hasMultiRowBlockComment(endText, syntax);
		for (String gap : gapTexts) {
			multiRowComment = multiRowComment || ListZone.hasMultiRowBlockComment(gap, syntax);
		}
		if (multiRowComment) {
			return false;
		}
		if (!contiguous) {
			if (DerivedRawSource.isStrict()) {
				logger.warning("Not contiguous, updated by position: the list of " + getParentNode().getClass().getSimpleName() + " at "
						+ first.getLastParsedFragment());
			}
			return false;
		}

		// the items in the order of the source: each one replaced by its own text
		if (nodesInModelOrder.equals(parsed)) {
			for (P2PPNode<CN, CT> node : parsed) {
				derivedRawSource.replace(node.getLastParsedFragment(), node.getTextualRepresentation(context));
			}
			return true;
		}
		if (nodesInModelOrder.isEmpty()) {
			// from the start before clamping: removeChild then takes the indentation of the row that follows (P2PP-D-1)
			removeChild(derivedRawSource, unclampedStart, zoneEnd);
			return true;
		}

		String indentString = sourceIndentation(first.getLastParsedFragment().getStartPosition());
		List<ListZone.Segment> gaps = new ArrayList<>();
		for (String gap : gapTexts) {
			gaps.add(ListZone.Segment.parse(gap, ListZone.Role.GAP));
		}
		List<ListZone.Item> items = new ArrayList<>();
		for (P2PPNode<?, CT> node : nodesInModelOrder) {
			int index = parsed.indexOf(node);
			items.add(new ListZone.Item(index, index >= 0 ? node.getTextualRepresentation(context) : newItemText(node, derivedContext, indentString)));
		}
		String separator = postlude + prelude;
		if (isRowStyle() && indentString != null) {
			if (!separator.endsWith("\n")) {
				separator = separator.replaceAll("\\s+$", "") + "\n";
			}
			separator = separator + indentString;
		}
		ListZone.Segment startSegment = ListZone.Segment.parse(startText, ListZone.Role.START);
		startSegment.startsAfterIndentation = clampedIndentation;
		ListZone.Segment endSegment = ListZone.Segment.parse(endText, ListZone.Role.END);
		endSegment.rowEndsAfter = zoneEnd.getPos() >= raw.getRow(zoneEnd.getLine() - 1).length();
		// the indentation of the row that opens the list: a delimiter closing the list goes back to it, what continues the statement
		// after the list is one level more, as the reindenter does (P2PP-D-22)
		String rowIndent = leadingWhitespace(raw.getRow(unclampedStart.getLine() - 1));
		String itemIndent = indentString != null && !indentString.isEmpty() ? indentString : rowIndent + "\t";
		// what follows the list, inside its zone or after it (a list whose postlude is empty, closed by the static contents after it)
		String rest = raw.makeFragment(zoneEnd, raw.getEndPosition()).getRawText();
		String afterList = skipLayoutAndComments(endText + rest.substring(0, Math.min(rest.length(), 4096)), syntax);
		String unit = root.makePrettyPrintContext().derive(Indentation.Indent).getResultingIndentation();
		boolean closes = false;
		List<String[]> pairs = new ArrayList<>(syntax.getAlignmentDelimiters());
		pairs.addAll(syntax.getBlockDelimiters());
		for (String[] pair : pairs) {
			closes |= afterList.startsWith(pair[1]);
		}
		ListZone.Layout layout = new ListZone.Layout(closes ? rowIndent : rowIndent + unit, itemIndent);
		String text = ListZone.rebuild(startSegment, gaps, endSegment, items, ListZone.Segment.parse(separator, ListZone.Role.GAP), layout);
		derivedRawSource.replace(raw.makeFragment(zoneStart, zoneEnd), text);
		return true;
	}

	/** The text after its leading layout and comments */
	private static String skipLayoutAndComments(String text, LexicalSyntax syntax) {
		String rest = text;
		while (true) {
			rest = rest.replaceAll("^\\s+", "");
			if (syntax.getLineComment() != null && rest.startsWith(syntax.getLineComment())) {
				int end = rest.indexOf('\n');
				rest = end < 0 ? "" : rest.substring(end);
			}
			else if (syntax.getBlockCommentStart() != null && syntax.getBlockCommentEnd() != null && rest.startsWith(syntax.getBlockCommentStart())) {
				int end = rest.indexOf(syntax.getBlockCommentEnd(), syntax.getBlockCommentStart().length());
				rest = end < 0 ? "" : rest.substring(end + syntax.getBlockCommentEnd().length());
			}
			else {
				return rest;
			}
		}
	}

	private static String leadingWhitespace(String row) {
		int i = 0;
		while (i < row.length() && (row.charAt(i) == ' ' || row.charAt(i) == '\t')) {
			i++;
		}
		return row.substring(0, i);
	}

	/**
	 * Text of a new item of a zone: its first row follows the indentation the zone gives it; the other rows of a child written on several
	 * rows are indented like the list
	 */
	private String newItemText(P2PPNode<?, CT> node, PrettyPrintContext derivedContext, String indentString) {
		String text = node.getTextualRepresentation(derivedContext.derive(Indentation.DoNotIndent));
		if (indentString == null || indentString.isEmpty()) {
			return text;
		}
		String[] rows = text.split("\n", -1);
		StringBuilder sb = new StringBuilder(rows[0]);
		for (int i = 1; i < rows.length; i++) {
			sb.append('\n');
			if (!rows[i].trim().isEmpty()) {
				sb.append(indentString);
			}
			sb.append(rows[i]);
		}
		return sb.toString();
	}

	/**
	 * Tell if the prelude of a child is the separator of this list (or only the indentation of its row): what goes when the child is
	 * removed. Not the prelude of a first item ("(" in "f(a)"): a guard written when two lists of the same type in one node shared their
	 * children (P2PP-D-19, fixed since), kept since nothing else ensures that the removed last item is not also the first one
	 */
	private boolean isSeparatorOrIndentation(RawSourceFragment prelude) {
		if (prelude == null) {
			return false;
		}
		String text = prelude.getRawText();
		if (text.trim().isEmpty()) {
			return true;
		}
		return getPrelude() != null && !getPrelude().trim().isEmpty() && text.trim().equals(getPrelude().trim());
	}

	private void removeChild(DerivedRawSource derivedRawSource, RawSourcePosition start, RawSourcePosition end) {
		RawSourceFragment parentFragment = getParentNode().getLastParsedFragment();
		if (parentFragment != null && start.isBefore(parentFragment.getStartPosition())) {
			start = parentFragment.getStartPosition();
			String following = end.getPos() == 0 ? sourceIndentation(end.increment(Math.min(end.getOuterType().getRow(end.getLine() - 1).length(),
					leadingWhitespaceLength(end))))
					: null;
			if (following != null && !following.isEmpty() && end.increment(following.length()).isBeforeOrEquals(parentFragment.getEndPosition())) {
				end = end.increment(following.length());
			}
		}
		derivedRawSource.remove(start.getOuterType().makeFragment(start, end));
	}

	private static int leadingWhitespaceLength(RawSourcePosition rowStart) {
		String row = rowStart.getOuterType().getRow(rowStart.getLine() - 1);
		int i = 0;
		while (i < row.length() && Character.isWhitespace(row.charAt(i))) {
			i++;
		}
		return i;
	}

	/**
	 * The first child of a node may start where the node does, and its prelude (the indentation of the row) before: that indentation
	 * belongs to the node (to the contents of the node of its own parent), and a change must stay inside the fragment of the node, whose
	 * text is derived on its own.
	 */
	private RawSourcePosition clampToParent(RawSourcePosition position) {
		RawSourceFragment parentFragment = getParentNode().getLastParsedFragment();
		if (parentFragment != null && position.isBefore(parentFragment.getStartPosition())) {
			return parentFragment.getStartPosition();
		}
		return position;
	}

	/**
	 * True when each child is on a row of its own, indented like the others: a list that indents its children, or one whose postlude
	 * ends the row (the annotations written before an FML declaration, one per row). Such a child has the indentation of its row as prelude.
	 */
	private boolean isRowStyle() {
		return StringUtils.isEmpty(getPrelude()) && (getIndentation() == Indentation.Indent
				|| (getPostlude() != null && getPostlude().endsWith(StringUtils.LINE_SEPARATOR)));
	}

	/**
	 * Text inserted at the first token of a row that is indented (the node itself, whose first contents is this list), and ending with a
	 * line separator: the token is pushed to a new row, which needs the same indentation. Without it the node would start at column 0
	 * (P2PP-D-1).
	 */
	private static String keepLineIndentation(RawSourcePosition at, String insertThis) {
		if (insertThis.endsWith("\n")) {
			String indentation = sourceIndentation(at);
			if (indentation != null && !indentation.isEmpty()) {
				return insertThis + indentation;
			}
		}
		return insertThis;
	}

	/**
	 * The whitespace that indents the row of a position, when only whitespace precedes the position on that row, null otherwise
	 */
	private static String sourceIndentation(RawSourcePosition position) {
		if (position == null || position.getLine() < 1) {
			return null;
		}
		String row = position.getOuterType().getRow(position.getLine() - 1);
		if (position.getPos() > row.length()) {
			return null;
		}
		String before = row.substring(0, position.getPos());
		return before.trim().isEmpty() ? before : null;
	}

	/**
	 * The indentation that new children must have, taken from the source: that of the first parsed child that stays, else that of the
	 * parent, one level deeper. Null when the source gives none (the context indentation is then applied).
	 */
	private String computeIndentString(List<P2PPNode<?, CT>> slots, PrettyPrintContext derivedContext) {
		if (!slots.isEmpty() && slots.get(0).getLastParsedFragment() != null) {
			String indentation = sourceIndentation(slots.get(0).getLastParsedFragment().getStartPosition());
			if (indentation != null) {
				return indentation;
			}
		}
		if (getParentNode().getLastParsedFragment() != null) {
			String indentation = sourceIndentation(getParentNode().getLastParsedFragment().getStartPosition());
			if (indentation != null) {
				return getIndentation() == Indentation.Indent ? indentation + derivedContext.getResultingIndentation() : indentation;
			}
		}
		return null;
	}

	/**
	 * Text of a new child. When the indentation of the source is known, the text is indented with it (every row of the child), instead of
	 * being indented by one level of the context, which is wrong as soon as the parent is not at the root.
	 */
	private String newChildText(P2PPNode<?, CT> childNode, PrettyPrintContext derivedContext, String indentString, RawSourcePosition at) {
		// An insertion that follows indentation already there (at the first token of an indented row) needs none of its own
		String alreadyThere = sourceIndentation(at);
		if (alreadyThere != null && !alreadyThere.isEmpty()) {
			indentString = null;
		}
		if (indentString == null) {
			return childNode.getTextualRepresentation(alreadyThere != null && !alreadyThere.isEmpty() && getIndentation() == Indentation.Indent
					? derivedContext.derive(Indentation.DoNotIndent) : derivedContext);
		}
		String text = childNode.getTextualRepresentation(derivedContext.derive(Indentation.DoNotIndent));
		StringBuilder sb = new StringBuilder();
		String[] rows = text.split("\n", -1);
		for (int i = 0; i < rows.length; i++) {
			if (i > 0) {
				sb.append('\n');
			}
			if (!rows[i].trim().isEmpty()) {
				sb.append(indentString);
			}
			sb.append(rows[i]);
		}
		return sb.toString();
	}

	/**
	 * Insert new children before the first parsed one, which stays the first of the parsed ones (but is no longer the first child).
	 * <ul>
	 * <li>When the first child has no prelude of its own (the separators follow the items: "a;" "b;"), the new items go in front of the
	 * prelude of the parsed one, each with its prelude and postlude.</li>
	 * <li>When it has one that the others do not have ("(" and ", " in "(a, b)"), the prelude of the parsed one is now the one of the first
	 * new item, and the parsed one needs the prelude of the following items: the new items go in front of it, each followed by the
	 * separator that now precedes the next item.</li>
	 * </ul>
	 */
	private void insertBeforeFirstParsed(DerivedRawSource derivedRawSource, PrettyPrintContext derivedContext,
			String indentString, List<P2PPNode<?, CT>> newNodes, P2PPNode<?, CT> firstParsed) {
		String prelude = getPrelude() != null ? getPrelude() : "";
		String postlude = getPostlude() != null ? getPostlude() : "";
		boolean firstHasOwnPrelude = preludeForFirstItem != null && !preludeForFirstItem.equals(prelude);
		StringBuilder insertThis = new StringBuilder();
		RawSourcePosition insertAt;
		if (firstHasOwnPrelude) {
			insertAt = firstParsed.getLastParsedFragment().getStartPosition();
			for (int k = 0; k < newNodes.size(); k++) {
				if (k > 0) {
					insertThis.append(prelude);
				}
				insertThis.append(newChildText(newNodes.get(k), derivedContext, indentString, insertAt)).append(postlude);
			}
			insertThis.append(prelude);
		}
		else {
			insertAt = firstParsed.getPrelude() != null ? clampToParent(firstParsed.getPrelude().getStartPosition())
					: firstParsed.getLastParsedFragment().getStartPosition();
			for (P2PPNode<?, CT> newNode : newNodes) {
				insertThis.append(prelude).append(newChildText(newNode, derivedContext, indentString, insertAt)).append(postlude);
			}
		}
		derivedRawSource.insert(insertAt, keepLineIndentation(insertAt, insertThis.toString()));
	}

	@Override
	public void initializePrettyPrint(P2PPNode<?, ?> rootNode, PrettyPrintContext context) {
		attachParsedNodes();
		handlePreludeAndPoslude(rootNode, context);
		List<? extends CT> allObjects = childrenObjectsSupplier.get();
		for (int i = 0; i < allObjects.size(); i++) {
			CT childObject = allObjects.get(i);
			P2PPNode<?, CT> childNode = getParentNode().getObjectNode(childObject);
			if (childNode != null) {
				childNode.initializePrettyPrint(rootNode, context.derive(getIndentation()));
				childNode.setRegisteredForContents(this);
			}
			else {
				logger.warning("Cannot find P2PPNode for object " + childObject);
			}
		}
	}

	/**
	 * The parsed children of this list: the nodes of the objects this list holds when the pretty-print is prepared (the model as parsed),
	 * in the order of the source. Computed at construction over all the children of the parent node whose object has the type of the list,
	 * which mixes two lists of the same type in one node (the return values and the parameters of a B operation): the first and the last
	 * items, and where an item goes, were those of the other list (P2PP-D-19).
	 */
	@SuppressWarnings("unchecked")
	private void attachParsedNodes() {
		List<? extends CT> objects = childrenObjectsSupplier.get();
		if (objects == null) {
			return;
		}
		ArrayList<P2PPNode<CN, CT>> attached = new ArrayList<>();
		// the direct children of the parent node only, as the nodes of this list are
		for (P2PPNode<?, ?> child : getParentNode().getChildren()) {
			if (child.getLastParsedFragment() != null && objects.contains(child.getModelObject()) && !attached.contains(child)) {
				attached.add((P2PPNode<CN, CT>) child);
			}
		}
		attached.sort((n1, n2) -> n1.getLastParsedFragment().getStartPosition().compareTo(n2.getLastParsedFragment().getStartPosition()));
		lastParsedNodes = attached;
	}

	/**
	 * Return list of all objects sorted by their position in the last parsed fragment
	 * 
	 * @return
	 */
	private List<? extends CT> getAllObjectsSortedByParsedPosition() {
		List<? extends CT> returned = new ArrayList<CT>(childrenObjectsSupplier.get());
		Collections.sort(returned, new Comparator<CT>() {
			@Override
			public int compare(CT o1, CT o2) {
				P2PPNode<?, CT> childNode1 = getParentNode().getObjectNode(o1);
				P2PPNode<?, CT> childNode2 = getParentNode().getObjectNode(o2);
				if (childNode1 == null && childNode2 == null) {
					return 0;
				}
				if (childNode1 == null) {
					return -1;
				}
				if (childNode2 == null) {
					return 1;
				}
				return childNode1.getLastParsedFragment().getStartPosition()
						.compareTo(childNode2.getLastParsedFragment().getStartPosition());
			}
		});
		return returned;
	}

	private void handlePreludeAndPoslude(P2PPNode<?, ?> rootNode, PrettyPrintContext context) {
		// List<? extends CT> allObjects = childrenObjectsSupplier.get();
		List<? extends CT> allObjects = getAllObjectsSortedByParsedPosition();
		for (int i = 0; i < allObjects.size(); i++) {
			CT childObject = allObjects.get(i);
			String applicablePrelude = getPrelude();
			if (i == 0 && preludeForFirstItem != null) {
				applicablePrelude = preludeForFirstItem;
			}
			if (StringUtils.isEmpty(applicablePrelude) && context.getIndentation() != Indentation.DoNotIndent) {
				applicablePrelude = context.getResultingIndentation();
			}

			String applicablePostlude = getPostlude();
			if (i == allObjects.size() - 1 && postludeForLastItem != null) {
				applicablePostlude = postludeForLastItem;
			}

			P2PPNode<?, CT> childNode = getParentNode().getObjectNode(childObject);

			if (childNode != null) {
				// An indented child has as prelude the indentation of its row, whatever its depth (not one level of the context)
				String sourceIndentation = null;
				if (isRowStyle() && (i > 0 || StringUtils.isEmpty(preludeForFirstItem)) && childNode.getLastParsedFragment() != null) {
					sourceIndentation = sourceIndentation(childNode.getLastParsedFragment().getStartPosition());
				}
				if (sourceIndentation != null && sourceIndentation.length() > 0) {
					RawSourcePosition start = childNode.getLastParsedFragment().getStartPosition();
					childNode.prelude = start.getOuterType().makeFragment(start.decrement(sourceIndentation.length()), start);
					childNode.indexMappedFragments();
				}
				else if (StringUtils.isNotEmpty(applicablePrelude)) {
					childNode.tryToIdentifyPrelude(applicablePrelude, rootNode);
				}
				if (StringUtils.isNotEmpty(applicablePostlude)) {
					childNode.tryToIdentifyPostlude(applicablePostlude, rootNode);
				}
			}
			else {
				logger.warning("Cannot find P2PPNode for object " + childObject);
			}
		}

	}

	/*@Override
	protected void debug(StringBuffer sb, int identation) {
		String indent = StringUtils.buildWhiteSpaceIndentation(identation * 2);
		sb.append(indent + "> " + getClass().getSimpleName() + "[" + getIdentifier() + "]" + " fragment=" + getFragment() + "["
				+ (getFragment() != null ? getFragment().getRawText() : "?") + "] prelude=" + getPreludeFragment() + " postlude="
				+ getPostludeFragment() + " insertionPoint=" + getInsertionPoint() + "\n");
	}*/

}
