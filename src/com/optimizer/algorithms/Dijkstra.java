package com.optimizer.algorithms;

import com.optimizer.graph.Graph;
import com.optimizer.model.Edge;
import java.util.*;

public class Dijkstra {

    static class Node implements Comparable<Node> {
        int v;
        double dist;

        Node(int v, double d) {
            this.v = v;
            this.dist = d;
        }

        public int compareTo(Node o) {
            return Double.compare(this.dist, o.dist);
        }
    }

    public double[] shortestPath(Graph g, int src, int n) {

        double[] dist = new double[n];
        boolean[] visited = new boolean[n];

        Arrays.fill(dist, Double.MAX_VALUE);
        dist[src] = 0;

        PriorityQueue<Node> pq = new PriorityQueue<>();
        pq.add(new Node(src, 0));

        while (!pq.isEmpty()) {
            Node cur = pq.poll();

            if (visited[cur.v]) continue;
            visited[cur.v] = true;

            for (Edge e : g.getNeighbors(cur.v)) {
                double newDist = dist[cur.v] + e.weight;

                if (newDist < dist[e.dest]) {
                    dist[e.dest] = newDist;
                    pq.add(new Node(e.dest, newDist));
                }
            }
        }

        return dist;
    }
}