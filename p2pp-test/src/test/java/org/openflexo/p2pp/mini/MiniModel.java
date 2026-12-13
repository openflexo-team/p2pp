package org.openflexo.p2pp.mini;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The model of the Mini language, the fixture language of the p2pp tests: plain objects, nothing from PAMELA.
 *
 * <pre>
 * unit U {
 *   abstract concept A extends B {
 *     field x : int;
 *     field c : int = {red, green};
 *     method m(a : int, b : string);
 *     method r, s <- n(a : int);
 *   }
 * }
 * </pre>
 *
 * Each construct is there to exercise one kind of pretty-printable contents (see {@link MiniNodes}).
 */
public final class MiniModel {

	private MiniModel() {
	}

	public static Unit unit(String name, Concept... concepts) {
		Unit returned = new Unit(name);
		returned.getConcepts().addAll(Arrays.asList(concepts));
		return returned;
	}

	public static Concept concept(String name, Member... members) {
		Concept returned = new Concept(name);
		returned.getMembers().addAll(Arrays.asList(members));
		return returned;
	}

	public static Field field(String name, String type) {
		return new Field(name, type == null ? null : new TypeRef(type));
	}

	public static Field constant(String name, String type) {
		return new Field(name, type == null ? null : new TypeRef(type)).setConst(true);
	}

	public static Method method(String name, Param... params) {
		Method returned = new Method(name);
		returned.getParams().addAll(Arrays.asList(params));
		return returned;
	}

	public static Field values(Field field, String... values) {
		for (String v : values) {
			field.getValues().add(new Value(v));
		}
		return field;
	}

	public static Method results(Method method, Param... results) {
		method.getResults().addAll(Arrays.asList(results));
		return method;
	}

	public static Annotation annotation(String name) {
		return new Annotation(name);
	}

	public static Param param(String name, String type) {
		return new Param(name, type);
	}

	/** Canonical, indented dump of a model, used to compare two models */
	public interface Dumpable {
		void dump(StringBuilder sb, String indent);

		default String dump() {
			StringBuilder sb = new StringBuilder();
			dump(sb, "");
			return sb.toString();
		}
	}

	public static class Unit implements Dumpable {
		private String name;
		private final List<Concept> concepts = new ArrayList<>();

		public Unit(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public List<Concept> getConcepts() {
			return concepts;
		}

		@Override
		public void dump(StringBuilder sb, String indent) {
			sb.append(indent).append("unit ").append(name).append("\n");
			for (Concept c : concepts) {
				c.dump(sb, indent + "  ");
			}
		}
	}

	public static class Concept implements Dumpable {
		private String name;
		private boolean isAbstract;
		private String parentName;
		private final List<Member> members = new ArrayList<>();
		private final List<Annotation> annotations = new ArrayList<>();

		public Concept(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public boolean isAbstract() {
			return isAbstract;
		}

		public Concept setAbstract(boolean isAbstract) {
			this.isAbstract = isAbstract;
			return this;
		}

		public String getParentName() {
			return parentName;
		}

		public Concept setParentName(String parentName) {
			this.parentName = parentName;
			return this;
		}

		public List<Member> getMembers() {
			return members;
		}

		/** Written on rows of their own before the concept: the first contents of the node of a concept */
		public List<Annotation> getAnnotations() {
			return annotations;
		}

		@Override
		public void dump(StringBuilder sb, String indent) {
			for (Annotation a : annotations) {
				sb.append(indent).append("annotation ").append(a.getName()).append("\n");
			}
			sb.append(indent).append("concept ").append(name);
			if (isAbstract) {
				sb.append(" abstract");
			}
			if (parentName != null) {
				sb.append(" extends ").append(parentName);
			}
			sb.append("\n");
			for (Member m : members) {
				m.dump(sb, indent + "  ");
			}
		}
	}

	public static class Annotation {
		private String name;

		public Annotation(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}
	}

	public abstract static class Member implements Dumpable {
		private String name;

		protected Member(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}
	}

	public static class Field extends Member {
		private TypeRef type;
		private boolean isConst;
		private final List<Value> values = new ArrayList<>();

		public Field(String name, TypeRef type) {
			super(name);
			this.type = type;
		}

		public TypeRef getType() {
			return type;
		}

		/** A constant is written with {@code const} instead of {@code field} (the type is optional in both cases) */
		public boolean isConst() {
			return isConst;
		}

		public Field setConst(boolean isConst) {
			this.isConst = isConst;
			return this;
		}

		public void setType(TypeRef type) {
			this.type = type;
		}

		/**
		 * The initial values of the field, {@code = {a, b, c}}: a list delimited by a prelude for its first item and a postlude for its last
		 * one, separated by the prelude of its other items (the shape of the B sets), written only when it is not empty
		 */
		public List<Value> getValues() {
			return values;
		}

		@Override
		public void dump(StringBuilder sb, String indent) {
			sb.append(indent).append(isConst ? "const " : "field ").append(getName()).append(type != null ? " : " + type.getName() : "").append("\n");
			for (Value v : values) {
				sb.append(indent).append("  value ").append(v.getName()).append("\n");
			}
		}
	}

	public static class Method extends Member {
		private final List<Param> params = new ArrayList<>();
		private final List<Param> results = new ArrayList<>();

		public Method(String name) {
			super(name);
		}

		public List<Param> getParams() {
			return params;
		}

		/**
		 * The results of the method, {@code r, s <- m(...)}: a second list of {@link Param} in the same node as the parameters (the shape of
		 * the return values and parameters of a B operation)
		 */
		public List<Param> getResults() {
			return results;
		}

		@Override
		public void dump(StringBuilder sb, String indent) {
			sb.append(indent).append("method ").append(getName()).append("\n");
			for (Param r : results) {
				sb.append(indent).append("  result ").append(r.getName()).append(r.getType() != null ? " : " + r.getType() : "").append("\n");
			}
			for (Param p : params) {
				p.dump(sb, indent + "  ");
			}
		}
	}

	public static class Param implements Dumpable {
		private String name;
		private String type;

		public Param(String name, String type) {
			this.name = name;
			this.type = type;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		@Override
		public void dump(StringBuilder sb, String indent) {
			sb.append(indent).append("param ").append(name).append(type != null ? " : " + type : "").append("\n");
		}
	}

	/** An initial value of a field */
	public static class Value {
		private String name;

		public Value(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}
	}

	/** The type of a field: an object of its own, so that a field pretty-prints it through a single-child contents */
	public static class TypeRef {
		private String name;

		public TypeRef(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}
	}
}
