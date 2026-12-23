package com.msp.net.geodbscan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Queue;

/**
 * DBSCAN density-based spatial clustering for GPS (lat/lon) coordinates using Haversine distance.
 */
public final class GeoDbscanClusterer {

    public record GeoPoint(String id, double lat, double lon) {
    }

    public record ClusteringResult(List<List<GeoPoint>> clusters, List<GeoPoint> noise) {
    }

    private static final double EARTH_RADIUS_M = 6_371_008.8;

    private GeoDbscanClusterer() {
    }

    public static ClusteringResult cluster(List<GeoPoint> points, double epsilonMeters, int minPoints) {
        Objects.requireNonNull(points, "points must not be null");
        if (epsilonMeters <= 0 || minPoints < 1) {
            throw new IllegalArgumentException("epsilonMeters must be > 0 and minPoints >= 1");
        }
        int n = points.size();
        int[] labels = new int[n]; // 0=unvisited, -1=noise, >0=clusterId
        int clusterId = 0;

        for (int i = 0; i < n; i++) {
            if (labels[i] != 0) continue;
            List<Integer> neighbors = regionQuery(points, i, epsilonMeters);
            if (neighbors.size() < minPoints) {
                labels[i] = -1;
            } else {
                clusterId++;
                expandCluster(points, labels, i, neighbors, clusterId, epsilonMeters, minPoints);
            }
        }

        List<List<GeoPoint>> clusters = new ArrayList<>(clusterId);
        for (int c = 0; c < clusterId; c++) clusters.add(new ArrayList<>());
        List<GeoPoint> noise = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            if (labels[i] == -1) {
                noise.add(points.get(i));
            } else if (labels[i] > 0) {
                clusters.get(labels[i] - 1).add(points.get(i));
            }
        }
        return new ClusteringResult(
                clusters.stream().map(List::copyOf).toList(),
                List.copyOf(noise));
    }

    private static void expandCluster(
            List<GeoPoint> points, int[] labels, int seedIdx, List<Integer> seeds,
            int clusterId, double eps, int minPts) {
        labels[seedIdx] = clusterId;
        Queue<Integer> queue = new ArrayDeque<>(seeds);
        while (!queue.isEmpty()) {
            int curr = queue.poll();
            if (labels[curr] == -1) {
                labels[curr] = clusterId;
            }
            if (labels[curr] != 0) continue;
            labels[curr] = clusterId;
            List<Integer> currNeighbors = regionQuery(points, curr, eps);
            if (currNeighbors.size() >= minPts) {
                queue.addAll(currNeighbors);
            }
        }
    }

    private static List<Integer> regionQuery(List<GeoPoint> pts, int idx, double eps) {
        GeoPoint p = pts.get(idx);
        List<Integer> res = new ArrayList<>();
        for (int i = 0; i < pts.size(); i++) {
            GeoPoint q = pts.get(i);
            if (haversineMeters(p.lat(), p.lon(), q.lat(), q.lon()) <= eps) {
                res.add(i);
            }
        }
        return res;
    }

    private static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
