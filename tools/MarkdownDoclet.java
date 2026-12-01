import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.EndElementTree;
import com.sun.source.doctree.EntityTree;
import com.sun.source.doctree.LinkTree;
import com.sun.source.doctree.LiteralTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.doctree.ReturnTree;
import com.sun.source.doctree.SeeTree;
import com.sun.source.doctree.StartElementTree;
import com.sun.source.doctree.TextTree;
import com.sun.source.doctree.ThrowsTree;
import com.sun.source.doctree.UnknownBlockTagTree;
import com.sun.source.doctree.UnknownInlineTagTree;
import com.sun.source.doctree.ValueTree;
import com.sun.source.util.DocTrees;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import jdk.javadoc.doclet.Doclet;
import jdk.javadoc.doclet.DocletEnvironment;
import jdk.javadoc.doclet.Reporter;

/**
 * A javadoc doclet that writes the reference as markdown, from the same sources and comments as the
 * HTML Javadoc: one page per public top-level type (OUT/fully.qualified.Name.md) and one per
 * package (OUT/package.name.md). tools/reference.sh runs it, then tools/llms.mjs, which lists these
 * pages in llms.txt and fails on a link that does not resolve.
 *
 *   javadoc -doclet MarkdownDoclet -docletpath DIR --out OUT -sourcepath src/main/java \
 *     -subpackages co.astrada.client -classpath CLASSPATH
 *
 * A {@code {@link}} to a documented type becomes a link to its page; anything else is code text.
 * The generated JSON plumbing of the models (fromJson, toJson, validateJsonElement, the
 * CustomTypeAdapterFactory, the SERIALIZED_NAME_ constants, openapiFields) is left out: the SDK calls it itself.
 */
public class MarkdownDoclet implements Doclet {
    private static final Set<String> PLUMBING_METHODS = Set.of(
        "fromJson", "toJson", "validateJsonElement", "equals", "hashCode", "toString");
    private static final Set<String> PLUMBING_TYPES = Set.of("CustomTypeAdapterFactory");
    private static final Pattern PLUMBING_FIELDS = Pattern.compile("SERIALIZED_NAME_.*|openapiFields|openapiRequiredFields");

    private String out;
    private Reporter reporter;
    private DocTrees trees;
    /** Every documented top-level type, by qualified and by simple name. */
    private final Map<String, String> pageOf = new HashMap<>();

    @Override
    public void init(Locale locale, Reporter reporter) {
        this.reporter = reporter;
    }

    @Override
    public String getName() {
        return "MarkdownDoclet";
    }

    @Override
    public Set<? extends Option> getSupportedOptions() {
        return Set.of(new Option() {
            @Override
            public int getArgumentCount() {
                return 1;
            }

            @Override
            public String getDescription() {
                return "the directory the markdown pages are written to";
            }

            @Override
            public Kind getKind() {
                return Kind.STANDARD;
            }

            @Override
            public List<String> getNames() {
                return List.of("--out");
            }

            @Override
            public String getParameters() {
                return "DIR";
            }

            @Override
            public boolean process(String option, List<String> arguments) {
                out = arguments.get(0);
                return true;
            }
        });
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latest();
    }

    @Override
    public boolean run(DocletEnvironment env) {
        if (out == null) {
            reporter.print(javax.tools.Diagnostic.Kind.ERROR, "MarkdownDoclet: --out DIR is required");
            return false;
        }
        trees = env.getDocTrees();
        List<TypeElement> types = ElementFilter.typesIn(env.getIncludedElements()).stream()
            .filter(t -> t.getEnclosingElement().getKind() == ElementKind.PACKAGE)
            .filter(t -> t.getModifiers().contains(Modifier.PUBLIC))
            .sorted(Comparator.comparing(t -> t.getQualifiedName().toString()))
            .collect(Collectors.toList());
        Map<String, Integer> simpleCount = new HashMap<>();
        for (TypeElement type : types) {
            simpleCount.merge(type.getSimpleName().toString(), 1, Integer::sum);
        }
        for (TypeElement type : types) {
            String page = type.getQualifiedName() + ".md";
            pageOf.put(type.getQualifiedName().toString(), page);
            if (simpleCount.get(type.getSimpleName().toString()) == 1) {
                pageOf.put(type.getSimpleName().toString(), page);
            }
        }
        try {
            Path dir = Paths.get(out);
            Files.createDirectories(dir);
            Map<String, List<TypeElement>> byPackage = new TreeMap<>();
            for (TypeElement type : types) {
                byPackage.computeIfAbsent(packageOf(type).getQualifiedName().toString(), k -> new ArrayList<>()).add(type);
                write(dir.resolve(type.getQualifiedName() + ".md"), typePage(type));
            }
            for (PackageElement pkg : ElementFilter.packagesIn(env.getIncludedElements())) {
                List<TypeElement> members = byPackage.getOrDefault(pkg.getQualifiedName().toString(), List.of());
                if (!members.isEmpty()) {
                    write(dir.resolve(pkg.getQualifiedName() + ".md"), packagePage(pkg, members));
                }
            }
            System.out.println("MarkdownDoclet: " + types.size() + " types in " + byPackage.size() + " packages to " + dir);
            return true;
        } catch (IOException e) {
            reporter.print(javax.tools.Diagnostic.Kind.ERROR, "MarkdownDoclet: " + e);
            return false;
        }
    }

    private static void write(Path path, String text) throws IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static PackageElement packageOf(Element e) {
        while (!(e instanceof PackageElement)) {
            e = e.getEnclosingElement();
        }
        return (PackageElement) e;
    }

    private String packagePage(PackageElement pkg, List<TypeElement> members) {
        StringBuilder md = new StringBuilder("# package " + pkg.getQualifiedName() + "\n\n");
        String comment = body(pkg);
        if (!comment.isEmpty()) {
            md.append(comment).append("\n\n");
        }
        md.append("## Types\n\n");
        for (TypeElement type : members) {
            md.append("- [").append(type.getSimpleName()).append("](").append(type.getQualifiedName()).append(".md)");
            String first = firstSentence(type);
            md.append(first.isEmpty() ? "" : ": " + first).append('\n');
        }
        return md.toString();
    }

    private String typePage(TypeElement type) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(kindName(type)).append(' ').append(type.getQualifiedName()).append("\n\n");
        md.append("```java\n").append(typeSignature(type)).append("\n```\n\n");
        String comment = body(type);
        md.append(comment.isEmpty() ? "(no description)" : comment).append("\n\n");
        md.append(blockTags(type));
        members(md, type, "##");
        for (TypeElement nested : ElementFilter.typesIn(type.getEnclosedElements())) {
            if (!nested.getModifiers().contains(Modifier.PUBLIC) || PLUMBING_TYPES.contains(nested.getSimpleName().toString())) {
                continue;
            }
            md.append("## ").append(kindName(nested)).append(' ').append(type.getSimpleName()).append('.')
                .append(nested.getSimpleName()).append("\n\n");
            md.append("```java\n").append(typeSignature(nested)).append("\n```\n\n");
            String nestedComment = body(nested);
            if (!nestedComment.isEmpty()) {
                md.append(nestedComment).append("\n\n");
            }
            members(md, nested, "###");
        }
        return md.toString().replaceAll("\n{3,}", "\n\n").trim() + "\n";
    }

    private void members(StringBuilder md, TypeElement type, String level) {
        List<VariableElement> constants = new ArrayList<>();
        List<VariableElement> fields = new ArrayList<>();
        for (VariableElement field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (field.getKind() == ElementKind.ENUM_CONSTANT) {
                constants.add(field);
            } else if (isPublic(field, type) && !PLUMBING_FIELDS.matcher(field.getSimpleName()).matches()) {
                fields.add(field);
            }
        }
        if (!constants.isEmpty()) {
            md.append(level).append(" Constants\n\n");
            for (VariableElement constant : constants) {
                String comment = firstSentence(constant);
                md.append("- `").append(constant.getSimpleName()).append('`').append(comment.isEmpty() ? "" : ": " + comment).append('\n');
            }
            md.append('\n');
        }
        for (VariableElement field : fields) {
            md.append(level).append(' ').append(field.getSimpleName()).append("\n\n```java\n")
                .append(modifiers(field)).append(simple(field.asType())).append(' ').append(field.getSimpleName())
                .append("\n```\n\n");
            appendComment(md, field);
        }
        for (ExecutableElement ctor : ElementFilter.constructorsIn(type.getEnclosedElements())) {
            if (isPublic(ctor, type) && type.getKind() != ElementKind.ENUM) {
                executable(md, ctor, type.getSimpleName().toString(), level);
            }
        }
        for (ExecutableElement method : ElementFilter.methodsIn(type.getEnclosedElements())) {
            String name = method.getSimpleName().toString();
            if (!isPublic(method, type) || PLUMBING_METHODS.contains(name)) {
                continue;
            }
            if (type.getKind() == ElementKind.ENUM && (name.equals("values") || name.equals("valueOf")) && trees.getDocCommentTree(method) == null) {
                continue;
            }
            executable(md, method, name, level);
        }
    }

    /** Public, or an interface or annotation member that is not private (Java 9+ private interface methods). */
    private static boolean isPublic(Element member, TypeElement owner) {
        Set<Modifier> modifiers = member.getModifiers();
        if (modifiers.contains(Modifier.PUBLIC)) {
            return true;
        }
        boolean interfaceLike = owner.getKind() == ElementKind.INTERFACE || owner.getKind() == ElementKind.ANNOTATION_TYPE;
        return interfaceLike && !modifiers.contains(Modifier.PRIVATE);
    }

    private void executable(StringBuilder md, ExecutableElement e, String name, String level) {
        String params = e.getParameters().stream().map(p -> simple(p.asType()) + " " + p.getSimpleName())
            .collect(Collectors.joining(", "));
        md.append(level).append(' ').append(name).append('(')
            .append(e.getParameters().stream().map(p -> simple(p.asType())).collect(Collectors.joining(", ")))
            .append(")\n\n```java\n").append(modifiers(e)).append(typeParameters(e.getTypeParameters()));
        if (e.getKind() == ElementKind.METHOD) {
            md.append(simple(e.getReturnType())).append(' ');
        }
        md.append(name).append('(').append(params).append(')');
        if (!e.getThrownTypes().isEmpty()) {
            md.append(" throws ").append(e.getThrownTypes().stream().map(MarkdownDoclet::simple).collect(Collectors.joining(", ")));
        }
        md.append("\n```\n\n");
        appendComment(md, e);
    }

    private void appendComment(StringBuilder md, Element e) {
        String comment = body(e);
        if (!comment.isEmpty()) {
            md.append(comment).append("\n\n");
        }
        md.append(blockTags(e));
    }

    private static String kindName(TypeElement type) {
        switch (type.getKind()) {
            case INTERFACE: return "interface";
            case ENUM: return "enum";
            case ANNOTATION_TYPE: return "annotation";
            default: return type.getKind().name().equals("RECORD") ? "record" : "class";
        }
    }

    private static String modifiers(Element e) {
        Set<Modifier> shown = new LinkedHashSet<>(e.getModifiers());
        shown.remove(Modifier.NATIVE);
        shown.remove(Modifier.SYNCHRONIZED);
        shown.remove(Modifier.TRANSIENT);
        shown.remove(Modifier.VOLATILE);
        shown.remove(Modifier.STRICTFP);
        return shown.isEmpty() ? "" : shown.stream().map(Modifier::toString).collect(Collectors.joining(" ")) + " ";
    }

    private static String typeParameters(List<? extends TypeParameterElement> params) {
        if (params.isEmpty()) {
            return "";
        }
        return "<" + params.stream().map(p -> {
            String bounds = p.getBounds().stream().filter(b -> !b.toString().equals("java.lang.Object"))
                .map(MarkdownDoclet::simple).collect(Collectors.joining(" & "));
            return p.getSimpleName() + (bounds.isEmpty() ? "" : " extends " + bounds);
        }).collect(Collectors.joining(", ")) + "> ";
    }

    private static String typeSignature(TypeElement type) {
        Set<Modifier> mods = new LinkedHashSet<>(type.getModifiers());
        if (type.getKind() == ElementKind.INTERFACE) {
            mods.remove(Modifier.ABSTRACT);
        }
        if (type.getKind() == ElementKind.ENUM) {
            mods.remove(Modifier.FINAL);
        }
        StringBuilder s = new StringBuilder();
        for (Modifier m : mods) {
            s.append(m).append(' ');
        }
        s.append(kindName(type)).append(' ').append(type.getSimpleName());
        String tp = typeParameters(type.getTypeParameters());
        if (!tp.isEmpty()) {
            s.append(tp.trim());
        }
        TypeMirror sup = type.getSuperclass();
        if (sup.getKind() == TypeKind.DECLARED && type.getKind() == ElementKind.CLASS
            && !sup.toString().equals("java.lang.Object")) {
            s.append(" extends ").append(simple(sup));
        }
        if (!type.getInterfaces().isEmpty()) {
            s.append(type.getKind() == ElementKind.INTERFACE ? " extends " : " implements ")
                .append(type.getInterfaces().stream().map(MarkdownDoclet::simple).collect(Collectors.joining(", ")));
        }
        return s.toString();
    }

    /** A type without its package names: java.util.List<co.astrada.client.model.Card> is List<Card>. */
    static String simple(TypeMirror type) {
        return simple(type.toString());
    }

    static String simple(String type) {
        return type.replaceAll("@\\S+\\s+", "").replaceAll("\\b(?:[a-z_][\\w]*\\.)+(?=[A-Z])", "");
    }

    private String firstSentence(Element e) {
        DocCommentTree tree = trees.getDocCommentTree(e);
        if (tree == null) {
            return "";
        }
        return new Converter().convert(tree.getFirstSentence()).replaceAll("\\s+", " ").trim();
    }

    private String body(Element e) {
        DocCommentTree tree = trees.getDocCommentTree(e);
        return tree == null ? "" : new Converter().convert(tree.getFullBody());
    }

    private String blockTags(Element e) {
        DocCommentTree tree = trees.getDocCommentTree(e);
        if (tree == null) {
            return "";
        }
        List<String> params = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (DocTree tag : tree.getBlockTags()) {
            switch (tag.getKind()) {
                case PARAM: {
                    ParamTree p = (ParamTree) tag;
                    String name = p.isTypeParameter() ? "<" + p.getName() + ">" : p.getName().toString();
                    params.add("- `" + name + "`: " + inline(((ParamTree) tag).getDescription()));
                    break;
                }
                case RETURN:
                    other.add("Returns: " + inline(((ReturnTree) tag).getDescription()));
                    break;
                case THROWS:
                case EXCEPTION: {
                    ThrowsTree t = (ThrowsTree) tag;
                    other.add("Throws `" + simple(t.getExceptionName().getSignature()) + "`: " + inline(t.getDescription()));
                    break;
                }
                case DEPRECATED:
                    other.add("Deprecated: " + inline(((com.sun.source.doctree.DeprecatedTree) tag).getBody()));
                    break;
                case SEE:
                    other.add("See: " + inline(((SeeTree) tag).getReference()));
                    break;
                case SINCE:
                    other.add("Since: " + inline(((com.sun.source.doctree.SinceTree) tag).getBody()));
                    break;
                case UNKNOWN_BLOCK_TAG: {
                    UnknownBlockTagTree u = (UnknownBlockTagTree) tag;
                    String text = new Converter().convert(u.getContent()).trim();
                    if (u.getTagName().equals("http.response.details")) {
                        other.add("Responses:\n\n" + text);
                    } else {
                        other.add(u.getTagName() + ": " + text);
                    }
                    break;
                }
                default:
                    break;
            }
        }
        StringBuilder md = new StringBuilder();
        if (!params.isEmpty()) {
            md.append("Parameters:\n\n").append(String.join("\n", params)).append("\n\n");
        }
        for (String line : other) {
            md.append(line).append("\n\n");
        }
        return md.toString();
    }

    private String inline(List<? extends DocTree> trees) {
        return new Converter().convert(trees).replaceAll("\\s*\n\\s*", " ").trim();
    }

    /** Javadoc comment trees to markdown: paragraphs, lists, code, links and the response tables. */
    private final class Converter {
        private final StringBuilder md = new StringBuilder();
        private boolean inPre;
        private List<List<StringBuilder>> table;
        private StringBuilder cell;

        String convert(List<? extends DocTree> body) {
            for (DocTree tree : body) {
                visit(tree);
            }
            String text = md.toString();
            // Lines outside code blocks lose the comment's indentation.
            StringBuilder result = new StringBuilder();
            boolean fenced = false;
            for (String line : text.split("\n", -1)) {
                if (line.trim().startsWith("```")) {
                    fenced = !fenced;
                    result.append(line.trim()).append('\n');
                } else {
                    result.append(fenced ? line : line.trim()).append('\n');
                }
            }
            return result.toString().replaceAll("\n{3,}", "\n\n").trim();
        }

        private void emit(String s) {
            if (cell != null) {
                cell.append(s);
            } else if (table == null) {
                md.append(s);
            }
        }

        private void visit(DocTree tree) {
            switch (tree.getKind()) {
                case TEXT:
                    emit(((TextTree) tree).getBody());
                    break;
                case ENTITY:
                    emit(entity(((EntityTree) tree).getName().toString()));
                    break;
                case CODE:
                    String code = ((LiteralTree) tree).getBody().getBody();
                    emit(inPre ? code : "`" + code + "`");
                    break;
                case LITERAL:
                    emit(((LiteralTree) tree).getBody().getBody());
                    break;
                case LINK:
                case LINK_PLAIN:
                    link((LinkTree) tree);
                    break;
                case VALUE: {
                    ValueTree v = (ValueTree) tree;
                    emit(v.getReference() == null ? "" : "`" + v.getReference().getSignature().replace('#', '.') + "`");
                    break;
                }
                case START_ELEMENT:
                    start((StartElementTree) tree);
                    break;
                case END_ELEMENT:
                    end(((EndElementTree) tree).getName().toString().toLowerCase(Locale.ROOT));
                    break;
                case UNKNOWN_INLINE_TAG:
                    for (DocTree child : ((UnknownInlineTagTree) tree).getContent()) {
                        visit(child);
                    }
                    break;
                case INHERIT_DOC:
                case COMMENT:
                    break;
                default:
                    emit(tree.toString());
            }
        }

        private void link(LinkTree link) {
            String signature = link.getReference().getSignature();
            String label = new Converter().convert(link.getLabel()).trim();
            String typePart = signature.contains("#") ? signature.substring(0, signature.indexOf('#')) : signature;
            String member = signature.contains("#") ? signature.substring(signature.indexOf('#') + 1) : "";
            String text = label.isEmpty()
                ? (typePart.isEmpty() ? member : simple(typePart) + (member.isEmpty() ? "" : "." + member))
                : label;
            String page = pageOf.get(typePart);
            if (page != null && !inPre && cell == null) {
                emit("[" + (label.isEmpty() ? "`" + text + "`" : text) + "](" + page + ")");
            } else {
                emit(label.isEmpty() && !inPre ? "`" + text + "`" : text);
            }
        }

        private void start(StartElementTree tag) {
            String name = tag.getName().toString().toLowerCase(Locale.ROOT);
            switch (name) {
                case "p": emit("\n\n"); break;
                case "br": emit("\n"); break;
                case "pre": inPre = true; emit("\n\n```\n"); break;
                case "ul": case "ol": emit("\n"); break;
                case "li": emit("\n- "); break;
                case "code": case "tt": if (!inPre) emit("`"); break;
                case "b": case "strong": emit("**"); break;
                case "i": case "em": emit("*"); break;
                case "h1": case "h2": case "h3": case "h4": case "h5": case "h6": emit("\n\n**"); break;
                case "table": table = new ArrayList<>(); break;
                case "tr": if (table != null) table.add(new ArrayList<>()); break;
                case "td": case "th":
                    if (table != null && !table.isEmpty()) {
                        cell = new StringBuilder();
                        table.get(table.size() - 1).add(cell);
                    }
                    break;
                default: break;
            }
        }

        private void end(String name) {
            switch (name) {
                case "pre":
                    inPre = false;
                    if (cell == null && table == null) {
                        md.setLength(md.toString().replaceAll("\\s+$", "").length());
                    }
                    emit("\n```\n\n");
                    break;
                case "ul": case "ol": emit("\n\n"); break;
                case "code": case "tt": if (!inPre) emit("`"); break;
                case "b": case "strong": emit("**"); break;
                case "i": case "em": emit("*"); break;
                case "h1": case "h2": case "h3": case "h4": case "h5": case "h6": emit("**\n\n"); break;
                case "td": case "th": cell = null; break;
                case "table": {
                    List<List<StringBuilder>> rows = table;
                    table = null;
                    cell = null;
                    md.append("\n\n");
                    for (int i = 0; i < rows.size(); i++) {
                        List<StringBuilder> row = rows.get(i);
                        md.append("| ").append(row.stream().map(c -> c.toString().replaceAll("\\s+", " ").trim().replace("|", "\\|"))
                            .collect(Collectors.joining(" | "))).append(" |\n");
                        if (i == 0) {
                            md.append(String.join("", Collections.nCopies(row.size(), "| --- "))).append("|\n");
                        }
                    }
                    md.append('\n');
                    break;
                }
                default: break;
            }
        }
    }

    private static final Pattern NUMERIC = Pattern.compile("#(x?)([0-9a-fA-F]+)");

    private static String entity(String name) {
        Matcher m = NUMERIC.matcher(name);
        if (m.matches()) {
            return new String(Character.toChars(Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16)));
        }
        switch (name) {
            case "lt": return "<";
            case "gt": return ">";
            case "amp": return "&";
            case "quot": return "\"";
            case "apos": return "'";
            case "nbsp": return " ";
            default: return "&" + name + ";";
        }
    }
}
