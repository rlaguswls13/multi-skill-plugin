package com.msp.fmt.svgpath;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 SVG path d-attribute command parser and bounding box estimator.
 */
public final class SvgPathCommandParser {

    private static final Pattern TOKEN = Pattern.compile("([MmLlHhVvCcQqZz])|([-+]?(?:\\d*\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?)");

    private SvgPathCommandParser() {
    }

    public record PathCommand(char command, double[] args) {
    }

    public record BoundingBox(double minX, double minY, double maxX, double maxY) {
        public double width() {
            return maxX - minX;
        }

        public double height() {
            return maxY - minY;
        }
    }

    public static List<PathCommand> parse(String d) {
        Objects.requireNonNull(d, "d must not be null");
        List<PathCommand> result = new ArrayList<>();
        Matcher m = TOKEN.matcher(d);
        Character currentCmd = null;
        List<Double> nums = new ArrayList<>();
        while (m.find()) {
            if (m.group(1) != null) {
                if (currentCmd != null) {
                    emitCommands(result, currentCmd, nums);
                    nums.clear();
                }
                currentCmd = m.group(1).charAt(0);
            } else {
                nums.add(Double.parseDouble(m.group(2)));
            }
        }
        if (currentCmd != null) {
            emitCommands(result, currentCmd, nums);
        }
        return List.copyOf(result);
    }

    public static BoundingBox computeBoundingBox(String d) {
        List<PathCommand> commands = parse(d);
        double cx = 0, cy = 0, sx = 0, sy = 0;
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        boolean hasPoint = false;

        for (PathCommand cmd : commands) {
            char c = cmd.command();
            double[] a = cmd.args();
            switch (c) {
                case 'M', 'L' -> {
                    cx = a[0]; cy = a[1];
                    if (c == 'M') { sx = cx; sy = cy; }
                }
                case 'm', 'l' -> {
                    cx += a[0]; cy += a[1];
                    if (c == 'm') { sx = cx; sy = cy; }
                }
                case 'H' -> cx = a[0];
                case 'h' -> cx += a[0];
                case 'V' -> cy = a[0];
                case 'v' -> cy += a[0];
                case 'Q' -> {
                    minX = Math.min(minX, a[0]); maxX = Math.max(maxX, a[0]);
                    minY = Math.min(minY, a[1]); maxY = Math.max(maxY, a[1]);
                    cx = a[2]; cy = a[3];
                }
                case 'q' -> {
                    minX = Math.min(minX, cx + a[0]); maxX = Math.max(maxX, cx + a[0]);
                    minY = Math.min(minY, cy + a[1]); maxY = Math.max(maxY, cy + a[1]);
                    cx += a[2]; cy += a[3];
                }
                case 'C' -> {
                    for (int i = 0; i < 4; i += 2) {
                        minX = Math.min(minX, a[i]); maxX = Math.max(maxX, a[i]);
                        minY = Math.min(minY, a[i + 1]); maxY = Math.max(maxY, a[i + 1]);
                    }
                    cx = a[4]; cy = a[5];
                }
                case 'c' -> {
                    for (int i = 0; i < 4; i += 2) {
                        minX = Math.min(minX, cx + a[i]); maxX = Math.max(maxX, cx + a[i]);
                        minY = Math.min(minY, cy + a[i + 1]); maxY = Math.max(maxY, cy + a[i + 1]);
                    }
                    cx += a[4]; cy += a[5];
                }
                case 'Z', 'z' -> {
                    cx = sx; cy = sy;
                }
                default -> { }
            }
            minX = Math.min(minX, cx); maxX = Math.max(maxX, cx);
            minY = Math.min(minY, cy); maxY = Math.max(maxY, cy);
            hasPoint = true;
        }
        return hasPoint ? new BoundingBox(minX, minY, maxX, maxY) : new BoundingBox(0, 0, 0, 0);
    }

    private static void emitCommands(List<PathCommand> out, char cmd, List<Double> nums) {
        int arity = switch (Character.toUpperCase(cmd)) {
            case 'Z' -> 0;
            case 'H', 'V' -> 1;
            case 'M', 'L' -> 2;
            case 'Q' -> 4;
            case 'C' -> 6;
            default -> throw new IllegalArgumentException("Unsupported SVG command: " + cmd);
        };
        if (arity == 0) {
            out.add(new PathCommand(cmd, new double[0]));
            return;
        }
        char cur = cmd;
        for (int i = 0; i + arity <= nums.size(); i += arity) {
            double[] slice = new double[arity];
            for (int j = 0; j < arity; j++) {
                slice[j] = nums.get(i + j);
            }
            out.add(new PathCommand(cur, slice));
            if (cur == 'M') cur = 'L';
            else if (cur == 'm') cur = 'l';
        }
    }
}
