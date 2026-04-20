package com.optimizer.graph;

import com.optimizer.model.Edge;
import java.util.*;

public class Graph {

    private Map<Integer, List<Edge>> adj = new HashMap<>();

    public void addEdge(int src, int dest, double weight) {
        adj.computeIfAbsent(src, k -> new ArrayList<>())
                .add(new Edge(dest, weight));
    }

    public List<Edge> getNeighbors(int node) {
        return adj.getOrDefault(node, new ArrayList<>());
    }
}