package com.optimizer.model;

public class Edge {
    public int dest;
    public double weight;

    public Edge(int dest, double weight) {
        this.dest = dest;
        this.weight = weight;
    }
}