package com.msp.net.geokdtree;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * 2D Lat/Lon KD-Tree for fast nearest-neighbor and k-NN spatial queries.
 */
public final class GeoKdTreeNearestNeighbor<T> {

    public record GeoItem<T>(double lat, double lon, T payload) {
    }

    public record Neighbor<T>(GeoItem<T> item, double distanceMeters) {
    }

    private static final double EARTH_RADIUS_M = 6_371_008.8;

    private static final class Node<T> {
        final GeoItem<T> item;
        final Node<T> left;
        final Node<T> right;
        final int axis;

        Node(GeoItem<T> item, Node<T> left, Node<T> right, int axis) {
            this.item = item;
            this.left = left;
            this.right = right;
            this.axis = axis;
        }
    }

    private final Node<T> root;
    private final int size;

    public GeoKdTreeNearestNeighbor(List<GeoItem<T>> items) {
        Objects.requireNonNull(items, "items must not be null");
        List<GeoItem<T>> copy = new ArrayList<>(items);
        this.size = copy.size();
        this.root = build(copy, 0, copy.size(), 0);
    }

    public int size() {
        return size;
    }

    public Optional<Neighbor<T>> nearest(double lat, double lon) {
        List<Neighbor<T>> list = kNearest(lat, lon, 1);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<Neighbor<T>> kNearest(double lat, double lon, int k) {
        if (k <= 0 || root == null) {
            return List.of();
        }
        PriorityQueue<Neighbor<T>> maxHeap = new PriorityQueue<>(
                Comparator.comparingDouble((Neighbor<T> n) -> n.distanceMeters()).reversed());
        search(root, lat, lon, k, maxHeap);
        List<Neighbor<T>> result = new ArrayList<>(maxHeap);
        result.sort(Comparator.comparingDouble(Neighbor::distanceMeters));
        return List.copyOf(result);
    }

    private Node<T> build(List<GeoItem<T>> list, int start, int end, int depth) {
        if (start >= end) return null;
        int axis = depth % 2;
        list.subList(start, end).sort(axis == 0
                ? Comparator.comparingDouble(GeoItem::lat)
                : Comparator.comparingDouble(GeoItem::lon));
        int mid = (start + end) >>> 1;
        return new Node<>(
                list.get(mid),
                build(list, start, mid, depth + 1),
                build(list, mid + 1, end, depth + 1),
                axis
        );
    }

    private void search(Node<T> node, double lat, double lon, int k, PriorityQueue<Neighbor<T>> heap) {
        if (node == null) return;
        double dist = haversineMeters(lat, lon, node.item.lat(), node.item.lon());
        if (heap.size() < k) {
            heap.offer(new Neighbor<>(node.item, dist));
        } else if (dist < heap.peek().distanceMeters()) {
            heap.poll();
            heap.offer(new Neighbor<>(node.item, dist));
        }

        double diff = (node.axis == 0) ? (lat - node.item.lat()) : (lon - node.item.lon());
        Node<T> near = diff < 0 ? node.left : node.right;
        Node<T> far = diff < 0 ? node.right : node.left;

        search(near, lat, lon, k, heap);

        double axisMeters = (node.axis == 0)
                ? haversineMeters(lat, lon, node.item.lat(), lon)
                : haversineMeters(lat, lon, lat, node.item.lon());
        if (heap.size() < k || axisMeters < heap.peek().distanceMeters()) {
            search(far, lat, lon, k, heap);
        }
    }

    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
