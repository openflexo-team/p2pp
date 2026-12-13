package org.openflexo.p2pp.mini;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.openflexo.p2pp.mini.MiniModel.Concept;
import org.openflexo.p2pp.testing.matrix.EditCase;
import org.openflexo.p2pp.mini.MiniModel.Field;
import org.openflexo.p2pp.mini.MiniModel.Member;
import org.openflexo.p2pp.mini.MiniModel.Method;
import org.openflexo.p2pp.mini.MiniModel.Param;
import org.openflexo.p2pp.mini.MiniModel.Unit;
import org.openflexo.p2pp.mini.MiniModel.Value;

/**
 * Generates every atomic edit of the model of a Mini source, with its position class: rename each object (to a shorter and a longer
 * name), flip each condition, change each type, add an object at every index of every list, remove each object, move each object to every
 * other index.
 * <p>
 * The names that are created ({@code gen}, {@code Gen}) must not be in the sources.
 */
public final class EditGenerator {

	private final String sourceName;
	private final String source;
	private final List<EditCase> cases = new ArrayList<>();

	private EditGenerator(String sourceName, String source) {
		this.sourceName = sourceName;
		this.source = source;
	}

	public static List<EditCase> generate(String sourceName, String source) throws MiniParseException {
		EditGenerator g = new EditGenerator(sourceName, source);
		g.generate(MiniDocument.parse(source).getUnit());
		return g.cases;
	}

	/**
	 * Generates the pairs of edits of one list applied in the same update (P2PP-F-3): on every list of the source (concepts, members,
	 * parameters, results, values), a first edit among adding at the first, middle and last position, removing the first, middle and last
	 * item, moving the first to the end, the last to the front and a middle one to the front, then a second edit of the same kinds on the
	 * list as the first one left it. Each case is grouped by list and pair of edits ({@code pair-param / remove-last+add-first}).
	 */
	public static List<EditCase> generatePairs(String sourceName, String source) throws MiniParseException {
		EditGenerator g = new EditGenerator(sourceName, source);
		g.generatePairs(MiniDocument.parse(source).getUnit());
		return g.cases;
	}

	/** A list of the model, as the edit commands address it */
	private static final class ListRef {
		final String kind;
		/** Path of the object holding the list, null for the concepts of the unit */
		final String owner;
		final List<String> names;

		ListRef(String kind, String owner, List<String> names) {
			this.kind = kind;
			this.owner = owner;
			this.names = names;
		}

		String path(String name) {
			return owner == null ? name : owner + "." + name;
		}

		String add(String name, int index) {
			switch (kind) {
				case "concept":
					return "add concept " + name + " at " + index;
				case "member":
					return "add field " + owner + " " + name + " : int at " + index;
				case "param":
					return "add param " + owner + " " + name + " : int at " + index;
				case "result":
					return "add result " + owner + " " + name + " at " + index;
				default:
					return "add value " + owner + " " + name + " at " + index;
			}
		}

		String newName(int n) {
			String base = kind.equals("concept") ? "Gen" : "gen";
			return n == 1 ? base : base + n;
		}
	}

	/** One edit of a list: its label, its command, and the names of the list after it */
	private static final class ListEdit {
		final String label;
		final String command;
		final List<String> after;

		ListEdit(String label, String command, List<String> after) {
			this.label = label;
			this.command = command;
			this.after = after;
		}
	}

	private static List<ListEdit> listEdits(ListRef list, List<String> names, int generated) {
		List<ListEdit> returned = new ArrayList<>();
		int n = names.size();
		String newName = list.newName(generated);
		for (int index : distinct(0, n / 2, n)) {
			if (index == n / 2 && index != 0 && index != n || index == 0 || index == n) {
				List<String> after = new ArrayList<>(names);
				after.add(index, newName);
				returned.add(new ListEdit("add-" + addPosition(n, index), list.add(newName, index), after));
			}
		}
		if (n > 0) {
			for (int index : distinct(0, n / 2, n - 1)) {
				List<String> after = new ArrayList<>(names);
				after.remove(index);
				returned.add(new ListEdit("remove-" + removePosition(n, index), "remove " + list.path(names.get(index)), after));
			}
		}
		if (n >= 2) {
			returned.add(move(list, names, 0, n - 1, "move-first-to-last"));
			returned.add(move(list, names, n - 1, 0, "move-last-to-first"));
		}
		if (n >= 3) {
			returned.add(move(list, names, n / 2, 0, "move-middle-to-first"));
		}
		return returned;
	}

	private static ListEdit move(ListRef list, List<String> names, int from, int to, String label) {
		List<String> after = new ArrayList<>(names);
		String name = after.remove(from);
		after.add(to, name);
		return new ListEdit(label, "move " + list.path(name) + " to " + to, after);
	}

	/** The values, without repetition, in their order */
	private static List<Integer> distinct(int... values) {
		List<Integer> returned = new ArrayList<>();
		for (int v : values) {
			if (v >= 0 && !returned.contains(v)) {
				returned.add(v);
			}
		}
		return returned;
	}

	private void generatePairs(Unit unit) {
		List<ListRef> lists = new ArrayList<>();
		List<String> concepts = new ArrayList<>();
		for (Concept c : unit.getConcepts()) {
			concepts.add(c.getName());
		}
		lists.add(new ListRef("concept", null, concepts));
		for (Concept c : unit.getConcepts()) {
			List<String> members = new ArrayList<>();
			for (Member m : c.getMembers()) {
				members.add(m.getName());
				String path = c.getName() + "." + m.getName();
				if (m instanceof Method) {
					lists.add(new ListRef("param", path, paramNames(((Method) m).getParams())));
					lists.add(new ListRef("result", path, paramNames(((Method) m).getResults())));
				}
				else {
					lists.add(new ListRef("value", path, names(((Field) m).getValues())));
				}
			}
			lists.add(new ListRef("member", c.getName(), members));
		}
		for (ListRef list : lists) {
			for (ListEdit first : listEdits(list, list.names, 1)) {
				for (ListEdit second : listEdits(list, first.after, 2)) {
					cases.add(new EditCase(sourceName, source, "pair-" + list.kind, first.label + "+" + second.label,
							Arrays.asList(first.command, second.command), null));
				}
			}
		}
	}

	private void add(String kind, String position, String edit, String inverse) {
		cases.add(new EditCase(sourceName, source, kind, position, Collections.singletonList(edit),
				inverse == null ? null : Collections.singletonList(inverse)));
	}

	private void generate(Unit unit) {
		renames("unit", "unit", unit.getName());
		for (Concept c : unit.getConcepts()) {
			renames(c.getName(), parentPath(c.getName()), c.getName());
			add("set-abstract", "-", "set abstract " + c.getName() + " " + !c.isAbstract(), "set abstract " + c.getName() + " " + c.isAbstract());
			String oldParent = c.getParentName() == null ? "none" : c.getParentName();
			for (String newParent : c.getParentName() == null ? Arrays.asList("Gen") : Arrays.asList("none", "Gen")) {
				add("set-parent", "-", "set parent " + c.getName() + " " + newParent, "set parent " + c.getName() + " " + oldParent);
			}
			for (Member m : c.getMembers()) {
				String path = c.getName() + "." + m.getName();
				renames(path, c.getName(), m.getName());
				if (m instanceof Field) {
					Field field = (Field) m;
					String oldType = field.getType() == null ? null : field.getType().getName();
					types(path, oldType);
					add("set-const", "-", "set const " + path + " " + !field.isConst(), "set const " + path + " " + field.isConst());
					add("replace-type", "-", "replace type " + path + " q", oldType == null ? "set type " + path + " none" : "replace type " + path + " " + oldType);
				}
				else {
					for (Param p : ((Method) m).getParams()) {
						String ppath = path + "." + p.getName();
						renames(ppath, path, p.getName());
						types(ppath, p.getType());
					}
				}
			}
		}

		// Concepts of the unit
		int n = unit.getConcepts().size();
		for (int i = 0; i <= n; i++) {
			add("add-concept", addPosition(n, i), "add concept Gen at " + i, "remove Gen");
			add("add-concept", addPosition(n, i), "add concept Gen abstract extends Z at " + i, "remove Gen");
		}
		for (int i = 0; i < n; i++) {
			String path = unit.getConcepts().get(i).getName();
			add("remove-concept", removePosition(n, i), "remove " + path, null);
			moves("move-concept", path, n, i);
		}

		// Annotations of the concepts: the first contents of a node
		for (Concept c : unit.getConcepts()) {
			int a = c.getAnnotations().size();
			for (int i = 0; i <= a; i++) {
				add("add-annotation", addPosition(a, i), "add annotation " + c.getName() + " Gen at " + i, "remove annotation " + c.getName() + " Gen");
			}
			for (int i = 0; i < a; i++) {
				add("remove-annotation", removePosition(a, i), "remove annotation " + c.getName() + " " + c.getAnnotations().get(i).getName(), null);
			}
		}

		// Members of the concepts
		for (Concept c : unit.getConcepts()) {
			// Values of the fields and results of the methods: delimited lists, and a second list of the same type in a node
			for (Member member : c.getMembers()) {
				String mpath = c.getName() + "." + member.getName();
				if (member instanceof Field) {
					listSingles("value", mpath, names(((Field) member).getValues()), i -> "add value " + mpath + " gen at " + i);
				}
				else {
					listSingles("result", mpath, paramNames(((Method) member).getResults()), i -> "add result " + mpath + " gen at " + i);
				}
			}
			int m = c.getMembers().size();
			for (int i = 0; i <= m; i++) {
				String pos = addPosition(m, i);
				add("add-member", pos, "add field " + c.getName() + " gen : int at " + i, "remove " + c.getName() + ".gen");
				add("add-member", pos, "add method " + c.getName() + " gen() at " + i, "remove " + c.getName() + ".gen");
				add("add-member", pos, "add method " + c.getName() + " gen(a : int, b : string) at " + i, "remove " + c.getName() + ".gen");
			}
			for (int i = 0; i < m; i++) {
				String path = c.getName() + "." + c.getMembers().get(i).getName();
				add("remove-member", removePosition(m, i), "remove " + path, null);
				moves("move-member", path, m, i);
			}

			// Parameters of the methods
			for (Member member : c.getMembers()) {
				if (member instanceof Method) {
					Method method = (Method) member;
					String mpath = c.getName() + "." + method.getName();
					int p = method.getParams().size();
					for (int i = 0; i <= p; i++) {
						add("add-param", addPosition(p, i), "add param " + mpath + " gen : int at " + i, "remove " + mpath + ".gen");
					}
					for (int i = 0; i < p; i++) {
						String path = mpath + "." + method.getParams().get(i).getName();
						add("remove-param", removePosition(p, i), "remove " + path, null);
						moves("move-param", path, p, i);
					}
				}
			}
		}
	}

	/** Add at every index, remove each item, move each item, rename each item of a list (values and results) */
	private void listSingles(String kind, String owner, List<String> names, java.util.function.IntFunction<String> add) {
		int n = names.size();
		for (int i = 0; i <= n; i++) {
			add("add-" + kind, addPosition(n, i), add.apply(i), "remove " + owner + ".gen");
		}
		for (int i = 0; i < n; i++) {
			String path = owner + "." + names.get(i);
			add("remove-" + kind, removePosition(n, i), "remove " + path, null);
			moves("move-" + kind, path, n, i);
			renames(path, owner, names.get(i));
		}
	}

	private static List<String> names(List<Value> values) {
		List<String> returned = new ArrayList<>();
		for (Value v : values) {
			returned.add(v.getName());
		}
		return returned;
	}

	private static List<String> paramNames(List<Param> params) {
		List<String> returned = new ArrayList<>();
		for (Param p : params) {
			returned.add(p.getName());
		}
		return returned;
	}

	private static String parentPath(String path) {
		int dot = path.lastIndexOf('.');
		return dot < 0 ? "unit" : path.substring(0, dot);
	}

	/** Rename of the object at path, whose name is oldName; parentPath is the path of its container (or "unit") */
	private void renames(String path, String parentPath, String oldName) {
		for (String newName : Arrays.asList("q", "RenamedWithALongName")) {
			String renamedPath = path.equals("unit") ? "unit" : (path.lastIndexOf('.') < 0 ? "" : path.substring(0, path.lastIndexOf('.') + 1)) + newName;
			add("rename", "-", "rename " + path + " to " + newName, "rename " + renamedPath + " to " + oldName);
		}
	}

	private void types(String path, String oldType) {
		String undo = "set type " + path + " " + (oldType == null ? "none" : oldType);
		for (String newType : Arrays.asList("q", "ALongTypeName")) {
			add("set-type", "-", "set type " + path + " " + newType, undo);
		}
		if (oldType != null) {
			add("set-type", "-", "set type " + path + " none", undo);
		}
	}

	private void moves(String kind, String path, int size, int index) {
		String name = path.substring(path.lastIndexOf('.') + 1);
		String listPath = path.contains(".") ? path.substring(0, path.lastIndexOf('.') + 1) : "";
		for (int target = 0; target < size; target++) {
			if (target != index) {
				String pos = target == 0 ? "first" : target == size - 1 ? "last" : "middle";
				add(kind, pos, "move " + path + " to " + target, "move " + listPath + name + " to " + index);
			}
		}
	}

	private static String addPosition(int size, int index) {
		return size == 0 ? "empty" : index == 0 ? "first" : index == size ? "last" : "middle";
	}

	private static String removePosition(int size, int index) {
		return size == 1 ? "only" : index == 0 ? "first" : index == size - 1 ? "last" : "middle";
	}
}
