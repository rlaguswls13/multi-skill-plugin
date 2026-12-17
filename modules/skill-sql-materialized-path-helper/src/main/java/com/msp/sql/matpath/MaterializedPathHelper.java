package com.msp.sql.matpath;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java Materialized Path hierarchy helper (e.g., {@code /root/electronics/laptops/}).
 */
public final class MaterializedPathHelper {

    private final String delimiter;

    public MaterializedPathHelper(String delimiter) {
        if (delimiter == null || delimiter.isEmpty()) {
            throw new IllegalArgumentException("delimiter must not be empty");
        }
        this.delimiter = delimiter;
    }

    public MaterializedPathHelper() {
        this("/");
    }

    public String rootPath(String rootId) {
        validateSegment(rootId);
        return delimiter + rootId + delimiter;
    }

    public String childPath(String parentPath, String childId) {
        validatePath(parentPath);
        validateSegment(childId);
        return parentPath + childId + delimiter;
    }

    public int depth(String path) {
        validatePath(path);
        return segments(path).size() - 1;
    }

    public List<String> segments(String path) {
        validatePath(path);
        String inner = path.substring(delimiter.length(), path.length() - delimiter.length());
        if (inner.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        int start = 0;
        while (true) {
            int idx = inner.indexOf(delimiter, start);
            if (idx < 0) {
                out.add(inner.substring(start));
                break;
            }
            out.add(inner.substring(start, idx));
            start = idx + delimiter.length();
        }
        return List.copyOf(out);
    }

    public boolean isDescendant(String ancestorPath, String candidatePath) {
        validatePath(ancestorPath);
        validatePath(candidatePath);
        return candidatePath.length() > ancestorPath.length() && candidatePath.startsWith(ancestorPath);
    }

    public String subtreeLikePattern(String ancestorPath) {
        validatePath(ancestorPath);
        return ancestorPath + "%";
    }

    public String reparent(String currentPath, String oldPrefix, String newParentPath) {
        validatePath(currentPath);
        validatePath(oldPrefix);
        validatePath(newParentPath);
        if (!currentPath.startsWith(oldPrefix)) {
            throw new IllegalArgumentException("currentPath does not start with oldPrefix");
        }
        List<String> oldSegs = segments(oldPrefix);
        String movedRoot = oldSegs.get(oldSegs.size() - 1);
        String suffix = currentPath.substring(oldPrefix.length());
        return newParentPath + movedRoot + delimiter + suffix;
    }

    private void validateSegment(String seg) {
        if (seg == null || seg.isBlank() || seg.contains(delimiter)) {
            throw new IllegalArgumentException("Invalid path segment: " + seg);
        }
    }

    private void validatePath(String path) {
        if (path == null || !path.startsWith(delimiter) || !path.endsWith(delimiter) || path.length() <= delimiter.length()) {
            throw new IllegalArgumentException("Invalid materialized path: " + path);
        }
    }
}
