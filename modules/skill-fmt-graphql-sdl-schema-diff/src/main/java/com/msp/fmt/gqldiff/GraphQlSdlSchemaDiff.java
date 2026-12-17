package com.msp.fmt.gqldiff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java GraphQL SDL schema diff engine.
 * Parses {@code type Name { field: Type }} definitions and flags removed types, removed fields,
 * and changed field types as breaking changes.
 */
public final class GraphQlSdlSchemaDiff {

    public record SchemaChange(boolean breaking, String description) {}

    private static final Pattern TYPE_BLOCK = Pattern.compile("\\btype\\s+(\\w+)\\s*\\{([^}]*)\\}");
    private static final Pattern FIELD_LINE = Pattern.compile("^\\s*(\\w+)(?:\\([^)]*\\))?\\s*:\\s*([^#\\r\\n]+)");

    private GraphQlSdlSchemaDiff() {
    }

    public static Map<String, Map<String, String>> parseTypes(String sdl) {
        Map<String, Map<String, String>> types = new LinkedHashMap<>();
        if (sdl == null || sdl.isBlank()) return Map.of();

        Matcher m = TYPE_BLOCK.matcher(sdl);
        while (m.find()) {
            String typeName = m.group(1);
            String body = m.group(2);
            Map<String, String> fields = new LinkedHashMap<>();
            for (String line : body.split("\\R")) {
                Matcher fm = FIELD_LINE.matcher(line);
                if (fm.find()) {
                    fields.put(fm.group(1), fm.group(2).trim());
                }
            }
            types.put(typeName, Collections.unmodifiableMap(fields));
        }
        return Collections.unmodifiableMap(types);
    }

    public static List<SchemaChange> diff(String oldSdl, String newSdl) {
        Map<String, Map<String, String>> oldTypes = parseTypes(oldSdl);
        Map<String, Map<String, String>> newTypes = parseTypes(newSdl);
        List<SchemaChange> changes = new ArrayList<>();

        for (var oldEntry : oldTypes.entrySet()) {
            String typeName = oldEntry.getKey();
            Map<String, String> newFields = newTypes.get(typeName);
            if (newFields == null) {
                changes.add(new SchemaChange(true, "Removed type " + typeName));
                continue;
            }
            for (var fieldEntry : oldEntry.getValue().entrySet()) {
                String fname = fieldEntry.getKey();
                String oldType = fieldEntry.getValue();
                String newType = newFields.get(fname);
                if (newType == null) {
                    changes.add(new SchemaChange(true, "Removed field " + typeName + "." + fname));
                } else if (!oldType.equals(newType)) {
                    changes.add(new SchemaChange(true,
                            "Changed field type " + typeName + "." + fname + ": " + oldType + " -> " + newType));
                }
            }
            for (String addedField : newFields.keySet()) {
                if (!oldEntry.getValue().containsKey(addedField)) {
                    changes.add(new SchemaChange(false, "Added field " + typeName + "." + addedField));
                }
            }
        }
        for (String addedType : newTypes.keySet()) {
            if (!oldTypes.containsKey(addedType)) {
                changes.add(new SchemaChange(false, "Added type " + addedType));
            }
        }
        return List.copyOf(changes);
    }
}
