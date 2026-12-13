package ro.nibiru.events.texts;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

/** {@link TextRules} on the values of a YAML (or JSON) file. Keys, ids, comments and the layout of the file stay as they are. */
final class YamlTexts {

    record Change(int line, String before, String after) {
    }

    record Result(String text, List<Change> changes) {
    }

    private YamlTexts() {
    }

    static Result fix(String source) {
        List<Change> changes = new ArrayList<>();
        StringBuilder out = new StringBuilder();
        int at = 0;
        List<ScalarNode> values = values(source);
        for (ScalarNode n : values) {
            String before = n.getValue(), after = TextRules.fix(before);
            if (before.equals(after) || TextRules.isId(before)) continue;
            int start = source.offsetByCodePoints(0, n.getStartMark().getIndex());
            int end = source.offsetByCodePoints(0, n.getEndMark().getIndex());
            boolean block = n.getScalarStyle() == DumperOptions.ScalarStyle.LITERAL
                    || n.getScalarStyle() == DumperOptions.ScalarStyle.FOLDED;
            out.append(source, at, start).append(block ? TextRules.fix(source.substring(start, end)) : quote(after));
            at = end;
            changes.add(new Change(n.getStartMark().getLine() + 1, before, after));
        }
        String text = out.append(source.substring(at)).toString();
        // The new file must hold the same values in the same places, with only the texts changed.
        if (!changes.isEmpty() && !values(text).stream().map(ScalarNode::getValue).toList()
                .equals(values.stream().map(n -> TextRules.isId(n.getValue()) ? n.getValue() : TextRules.fix(n.getValue())).toList())) {
            throw new IllegalStateException("the changed file would not read back the same");
        }
        return new Result(text, changes);
    }

    private static List<ScalarNode> values(String source) {
        List<ScalarNode> out = new ArrayList<>();
        collect(new Yaml(new LoaderOptions()).compose(new StringReader(source)), out, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out;
    }

    private static void collect(Node node, List<ScalarNode> out, Set<Node> seen) {
        if (node == null || !seen.add(node)) return;
        switch (node) {
            case ScalarNode s -> out.add(s);
            case SequenceNode s -> s.getValue().forEach(n -> collect(n, out, seen));
            case MappingNode m -> {
                for (NodeTuple t : m.getValue()) collect(t.getValueNode(), out, seen);
            }
            default -> { }
        }
    }

    private static String quote(String s) {
        return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t").replace("\r", "\\r") + '"';
    }
}
