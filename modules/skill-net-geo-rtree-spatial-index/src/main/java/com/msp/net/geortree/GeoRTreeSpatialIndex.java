package com.msp.net.geortree;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 2D Minimum Bounding Rectangle (MBR) R-Tree spatial index for intersection & containment queries.
 */
public final class GeoRTreeSpatialIndex<T> {

    public record BBox(double minX, double minY, double maxX, double maxY) {
        public BBox {
            if (minX > maxX || minY > maxY) {
                throw new IllegalArgumentException("Invalid BBox bounds");
            }
        }

        public boolean intersects(BBox other) {
            return this.minX <= other.maxX && this.maxX >= other.minX
                    && this.minY <= other.maxY && this.maxY >= other.minY;
        }

        public boolean contains(double x, double y) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY;
        }

        public double area() {
            return (maxX - minX) * (maxY - minY);
        }

        public BBox union(BBox other) {
            return new BBox(
                    Math.min(minX, other.minX), Math.min(minY, other.minY),
                    Math.max(maxX, other.maxX), Math.max(maxY, other.maxY));
        }
    }

    public record Entry<T>(BBox box, T payload) {
    }

    private static final class Node<T> {
        boolean leaf;
        BBox mbr;
        final List<Entry<T>> entries = new ArrayList<>();
        final List<Node<T>> children = new ArrayList<>();

        Node(boolean leaf) {
            this.leaf = leaf;
        }

        void recomputeMbr() {
            BBox acc = null;
            if (leaf) {
                for (Entry<T> e : entries) acc = (acc == null) ? e.box() : acc.union(e.box());
            } else {
                for (Node<T> c : children) acc = (acc == null) ? c.mbr : acc.union(c.mbr);
            }
            this.mbr = acc;
        }
    }

    private final int maxEntries;
    private Node<T> root = new Node<>(true);
    private int size = 0;

    public GeoRTreeSpatialIndex() {
        this(8);
    }

    public GeoRTreeSpatialIndex(int maxEntries) {
        if (maxEntries < 2) throw new IllegalArgumentException("maxEntries must be >= 2");
        this.maxEntries = maxEntries;
    }

    public void insert(BBox box, T payload) {
        Objects.requireNonNull(box, "box must not be null");
        Entry<T> entry = new Entry<>(box, payload);
        Node<T> split = insertInto(root, entry);
        size++;
        if (split != null) {
            Node<T> newRoot = new Node<>(false);
            newRoot.children.add(root);
            newRoot.children.add(split);
            newRoot.recomputeMbr();
            root = newRoot;
        }
    }

    public List<Entry<T>> queryIntersects(BBox queryBox) {
        Objects.requireNonNull(queryBox, "queryBox must not be null");
        List<Entry<T>> out = new ArrayList<>();
        if (root.mbr != null) {
            search(root, queryBox, out);
        }
        return List.copyOf(out);
    }

    public List<Entry<T>> queryPoint(double x, double y) {
        return queryIntersects(new BBox(x, y, x, y));
    }

    public int size() {
        return size;
    }

    private Node<T> insertInto(Node<T> node, Entry<T> entry) {
        if (node.leaf) {
            node.entries.add(entry);
            node.recomputeMbr();
            if (node.entries.size() > maxEntries) {
                return splitLeaf(node);
            }
            return null;
        }
        Node<T> best = chooseSubtree(node, entry.box());
        Node<T> split = insertInto(best, entry);
        if (split != null) {
            node.children.add(split);
        }
        node.recomputeMbr();
        if (node.children.size() > maxEntries) {
            return splitInternal(node);
        }
        return null;
    }

    private Node<T> chooseSubtree(Node<T> node, BBox box) {
        Node<T> best = node.children.get(0);
        double bestEnlargement = best.mbr.union(box).area() - best.mbr.area();
        for (int i = 1; i < node.children.size(); i++) {
            Node<T> c = node.children.get(i);
            double enl = c.mbr.union(box).area() - c.mbr.area();
            if (enl < bestEnlargement || (enl == bestEnlargement && c.mbr.area() < best.mbr.area())) {
                bestEnlargement = enl;
                best = c;
            }
        }
        return best;
    }

    private Node<T> splitLeaf(Node<T> node) {
        node.entries.sort((a, b) -> Double.compare(a.box().minX(), b.box().minX()));
        int mid = node.entries.size() / 2;
        Node<T> right = new Node<>(true);
        right.entries.addAll(node.entries.subList(mid, node.entries.size()));
        node.entries.subList(mid, node.entries.size()).clear();
        node.recomputeMbr();
        right.recomputeMbr();
        return right;
    }

    private Node<T> splitInternal(Node<T> node) {
        node.children.sort((a, b) -> Double.compare(a.mbr.minX(), b.mbr.minX()));
        int mid = node.children.size() / 2;
        Node<T> right = new Node<>(false);
        right.children.addAll(node.children.subList(mid, node.children.size()));
        node.children.subList(mid, node.children.size()).clear();
        node.recomputeMbr();
        right.recomputeMbr();
        return right;
    }

    private void search(Node<T> node, BBox query, List<Entry<T>> out) {
        if (node.mbr == null || !node.mbr.intersects(query)) return;
        if (node.leaf) {
            for (Entry<T> e : node.entries) {
                if (e.box().intersects(query)) out.add(e);
            }
        } else {
            for (Node<T> c : node.children) search(c, query, out);
        }
    }
}
