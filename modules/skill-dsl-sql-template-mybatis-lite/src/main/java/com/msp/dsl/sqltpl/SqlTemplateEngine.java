package com.msp.dsl.sqltpl;

import com.msp.dsl.sqltpl.SqlTemplate.ForeachNode;
import com.msp.dsl.sqltpl.SqlTemplate.IfNode;
import com.msp.dsl.sqltpl.SqlTemplate.Node;
import com.msp.dsl.sqltpl.SqlTemplate.SetNode;
import com.msp.dsl.sqltpl.SqlTemplate.TextNode;
import com.msp.dsl.sqltpl.SqlTemplate.WhereNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 MyBatis-lite dynamic SQL template binding engine.
 * <p>
 * Supports {@code <if test="...">}, {@code <where>}, {@code <set>}, {@code <foreach>},
 * and SQL-injection-safe {@code #{param}} parameter binding into {@link BoundSql}.
 */
public final class SqlTemplateEngine {

    private static final Set<String> SUPPORTED_TAGS = Set.of("if", "where", "set", "foreach");
    private static final Pattern TAG_PATTERN = Pattern.compile("<(/?)(if|where|set|foreach)(\\b[^>]*)?>");
    private static final Pattern ATTR_PATTERN = Pattern.compile("([A-Za-z_][A-Za-z0-9_-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");

    public SqlTemplateEngine() {
    }

    /**
     * Compiles a dynamic SQL template into a reusable {@link SqlTemplate}.
     */
    public SqlTemplate compile(String template) {
        if (template == null || template.isBlank()) {
            throw new SqlTemplateException("SQL template must not be null or blank");
        }
        List<Node> root = parse(template);
        return new SqlTemplate(root);
    }

    /**
     * Compiles and immediately binds a dynamic SQL template.
     */
    public BoundSql bind(String template, Map<String, ?> params) {
        return compile(template).bind(params);
    }

    /**
     * Static convenience helper.
     */
    public static BoundSql bindDefault(String template, Map<String, ?> params) {
        return new SqlTemplateEngine().bind(template, params);
    }

    private record OpenTag(String tagName, Map<String, String> attrs, List<Node> children) {
    }

    private static List<Node> parse(String template) {
        List<Node> root = new ArrayList<>();
        Deque<OpenTag> stack = new ArrayDeque<>();
        Matcher m = TAG_PATTERN.matcher(template);
        int lastPos = 0;

        while (m.find()) {
            if (m.start() > lastPos) {
                currentChildren(root, stack).add(new TextNode(template.substring(lastPos, m.start())));
            }
            boolean isClosing = "/".equals(m.group(1));
            String tagName = m.group(2);
            String attrStr = m.group(3) == null ? "" : m.group(3).trim();

            if (!SUPPORTED_TAGS.contains(tagName)) {
                throw new SqlTemplateException("Unsupported dynamic SQL tag: <" + tagName + ">");
            }

            if (isClosing) {
                if (stack.isEmpty()) {
                    throw new SqlTemplateException("Unexpected closing tag </" + tagName + ">");
                }
                OpenTag top = stack.pop();
                if (!top.tagName().equals(tagName)) {
                    throw new SqlTemplateException("Mismatched closing tag: expected </" + top.tagName() + "> but found </" + tagName + ">");
                }
                currentChildren(root, stack).add(buildNode(top));
            } else {
                Map<String, String> attrs = parseAttributes(attrStr);
                stack.push(new OpenTag(tagName, attrs, new ArrayList<>()));
            }
            lastPos = m.end();
        }

        if (lastPos < template.length()) {
            currentChildren(root, stack).add(new TextNode(template.substring(lastPos)));
        }

        if (!stack.isEmpty()) {
            throw new SqlTemplateException("Unclosed dynamic SQL tag: <" + stack.peek().tagName() + ">");
        }
        return root;
    }

    private static List<Node> currentChildren(List<Node> root, Deque<OpenTag> stack) {
        return stack.isEmpty() ? root : stack.peek().children();
    }

    private static Map<String, String> parseAttributes(String attrStr) {
        Map<String, String> attrs = new LinkedHashMap<>();
        if (attrStr.isEmpty()) {
            return attrs;
        }
        Matcher m = ATTR_PATTERN.matcher(attrStr);
        while (m.find()) {
            String key = m.group(1);
            String val = m.group(2) != null ? m.group(2) : m.group(3);
            attrs.put(key, val);
        }
        return attrs;
    }

    private static Node buildNode(OpenTag tag) {
        List<Node> children = List.copyOf(tag.children());
        return switch (tag.tagName()) {
            case "if" -> {
                String test = tag.attrs().get("test");
                if (test == null || test.isBlank()) {
                    throw new SqlTemplateException("<if> tag requires a non-blank test attribute");
                }
                yield new IfNode(test, children);
            }
            case "where" -> new WhereNode(children);
            case "set" -> new SetNode(children);
            case "foreach" -> {
                String collection = tag.attrs().get("collection");
                String item = tag.attrs().get("item");
                if (collection == null || collection.isBlank()) {
                    throw new SqlTemplateException("<foreach> requires a 'collection' attribute");
                }
                if (item == null || item.isBlank()) {
                    throw new SqlTemplateException("<foreach> requires an 'item' attribute");
                }
                String index = tag.attrs().getOrDefault("index", "");
                String open = tag.attrs().getOrDefault("open", "");
                String separator = tag.attrs().getOrDefault("separator", "");
                String close = tag.attrs().getOrDefault("close", "");
                yield new ForeachNode(collection, item, index, open, separator, close, children);
            }
            default -> throw new SqlTemplateException("Unsupported tag: " + tag.tagName());
        };
    }
}
