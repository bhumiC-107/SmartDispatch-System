package com.optimizer.optimizer;

import com.optimizer.model.*;
import com.optimizer.algorithms.HungarianAlgorithm;

import java.util.*;

public class DeliveryOptimizer {

    // Multi-factor cost + capacity constraint
    private double computeCost(Warehouse w, Customer c) {

        // Capacity constraint
        if (c.demand > w.capacity) {
            return 1e9;
        }

        double distance = Math.sqrt(
                Math.pow(w.x - c.x, 2) +
                        Math.pow(w.y - c.y, 2)
        );

        double demandFactor = c.demand * 0.5;
        double loadFactor = w.capacity * 0.3;

        return (distance * 0.7) + (demandFactor * 0.2) + (loadFactor * 0.1);
    }

    public double[][] buildCostMatrix(List<Warehouse> w, List<Customer> c) {

        int n = Math.max(w.size(), c.size());
        double[][] cost = new double[n][n];

        for (int i = 0; i < n; i++) {
            Arrays.fill(cost[i], 1e9);
        }

        for (int i = 0; i < w.size(); i++) {
            for (int j = 0; j < c.size(); j++) {
                cost[i][j] = computeCost(w.get(i), c.get(j));
            }
        }

        normalize(cost);
        return cost;
    }

    private void normalize(double[][] cost) {
        for (int i = 0; i < cost.length; i++) {
            double min = Double.MAX_VALUE;

            for (int j = 0; j < cost[i].length; j++) {
                min = Math.min(min, cost[i][j]);
            }

            for (int j = 0; j < cost[i].length; j++) {
                cost[i][j] -= min;
            }
        }
    }

    // Greedy (for comparison)
    public double greedy(List<Warehouse> w, List<Customer> c) {

        boolean[] used = new boolean[c.size()];
        double total = 0;

        for (int i = 0; i < w.size(); i++) {

            double min = Double.MAX_VALUE;
            int best = -1;

            for (int j = 0; j < c.size(); j++) {
                if (!used[j]) {
                    double cost = computeCost(w.get(i), c.get(j));
                    if (cost < min) {
                        min = cost;
                        best = j;
                    }
                }
            }

            if (best != -1) {
                used[best] = true;
                total += min;
            }
        }

        return total;
    }

    public void optimize(List<Warehouse> w, List<Customer> c) {

        double[][] cost = buildCostMatrix(w, c);

        HungarianAlgorithm solver = new HungarianAlgorithm(cost);
        int[] result = solver.execute();

        double total = 0;

        System.out.println("\n=== OPTIMAL DELIVERY PLAN ===");

        for (int i = 0; i < w.size(); i++) {

            if (result[i] < c.size()) {

                double actualCost = computeCost(w.get(i), c.get(result[i]));

                System.out.println(
                        "Warehouse " + w.get(i).id +
                                " → Customer " + c.get(result[i]).id +
                                " | Cost: " + actualCost
                );

                total += actualCost;
            }
        }

        double avgCost = total / w.size();

        System.out.println("\nTotal Optimized Cost: " + total);
        System.out.println("Average Cost per Delivery: " + avgCost);

        // Comparison
        double greedyCost = greedy(w, c);

        System.out.println("\n--- COMPARISON ---");
        System.out.println("Greedy Cost: " + greedyCost);
        System.out.println("Optimal Cost: " + total);

        double improvement = ((greedyCost - total) / greedyCost) * 100;
        System.out.println("Improvement: " + improvement + "%");
    }
}