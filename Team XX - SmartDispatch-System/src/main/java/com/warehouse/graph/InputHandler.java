package com.warehouse.graph;

import com.warehouse.database.DatabaseManager;
import com.warehouse.model.Customer;
import com.warehouse.model.DeliveryEdge;
import com.warehouse.model.Warehouse;

import java.util.List;
import java.util.stream.Collectors;

/**
 * InputHandler — your assigned module.
 *
 * Responsibilities:
 *  1. Load warehouses and customers from the database
 *  2. Build the BipartiteGraph (vertices + edges)
 *  3. Build the Adjacency Matrix (raw distances)
 *  4. Build the Cost Matrix    (normalised, for Hungarian Algorithm)
 *
 * How it fits in the pipeline:
 *   DatabaseManager
 *         ↓  (loads rows)
 *   InputHandler
 *         ↓  (produces)
 *   BipartiteGraph  +  double[][] costMatrix
 *         ↓
 *   DeliveryOptimizer (Hungarian Algorithm)
 */
public class InputHandler {

    // ── Fields ────────────────────────────────────────────────────────────────

    private final List<Warehouse> warehouses;    // all active warehouses
    private final List<Customer>  customers;     // all pending customers
    private final BipartiteGraph  graph;         // the bipartite graph

    private double[][] adjacencyMatrix;  // [W][C] = raw distance in km
    private double[][] costMatrix;       // [W][C] = normalised composite cost

    // Weight factors for the composite cost formula
    // These three must add up to 1.0 (100%)
    private static final double WEIGHT_DISTANCE = 0.35;  // 35%
    private static final double WEIGHT_TIME     = 0.35;  // 35%
    private static final double WEIGHT_COST     = 0.30;  // 30%

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Loads all data and builds every structure.
     * Call this once at application startup.
     *
     * @param db  the already-connected DatabaseManager
     */
    public InputHandler(DatabaseManager db) {
        // Step 1: Load vertices from the database
        this.warehouses = db.loadWarehouses();
        this.customers  = db.loadCustomers();

        System.out.printf("[InputHandler] Loaded %d warehouses, %d customers%n",
                warehouses.size(), customers.size());

        // Step 2: Build the bipartite graph (creates all edges with Haversine)
        this.graph = GraphBuilder.build(warehouses, customers);

        // Step 3: Build the raw adjacency matrix (distances)
        buildAdjacencyMatrix();

        // Step 4: Build the normalised cost matrix (for Hungarian Algorithm)
        buildCostMatrix();

        System.out.printf("[InputHandler] Adjacency matrix: %dx%d  Cost matrix: %dx%d%n",
                warehouses.size(), customers.size(),
                warehouses.size(), customers.size());
    }

    // ── Step 3: Adjacency Matrix ──────────────────────────────────────────────

    /**
     * Builds a W×C adjacency matrix where each cell [i][j] holds
     * the straight-line (Haversine) distance in km from warehouse i to customer j.
     *
     * Example for 3 warehouses × 3 customers:
     *
     *              C0-Pune   C1-Noida  C2-Mysore
     *   W0-Mumbai  [ 120.0,  1408.0,   937.0 ]
     *   W1-Delhi   [1174.0,    26.0,  2006.0 ]
     *   W2-Bangalr [ 635.0,  1910.0,   144.0 ]
     */
    private void buildAdjacencyMatrix() {
        int W = warehouses.size();
        int C = customers.size();

        // Create an empty 2D array with W rows and C columns
        adjacencyMatrix = new double[W][C];

        // Fill every cell with the Haversine distance
        for (int i = 0; i < W; i++) {
            for (int j = 0; j < C; j++) {
                Warehouse wh   = warehouses.get(i);
                Customer  cust = customers.get(j);

                double distKm = GraphBuilder.haversineKm(
                        wh.getLatitude(),   wh.getLongitude(),
                        cust.getLatitude(), cust.getLongitude()
                );

                adjacencyMatrix[i][j] = distKm;
            }
        }
    }

    // ── Step 4: Cost Matrix ───────────────────────────────────────────────────

    /**
     * Builds a W×C normalised cost matrix for the Hungarian Algorithm.
     *
     * Formula per cell [i][j]:
     *   composite = priorityMultiplier × (
     *       WEIGHT_DISTANCE × (dist[i][j] / maxDist)
     *     + WEIGHT_TIME     × (time[i][j] / maxTime)
     *     + WEIGHT_COST     × (shippingCost[i][j] / maxCost)
     *   )
     *
     * Normalisation (dividing by max) makes all values land between 0 and 1,
     * so that km, hours, and rupees can be fairly combined.
     *
     * Priority multiplier: LOW=1.0, NORMAL=1.5, HIGH=2.0, URGENT=3.0
     * A higher multiplier forces the algorithm to prefer nearby warehouses
     * for urgent orders.
     */
    private void buildCostMatrix() {
        int W = warehouses.size();
        int C = customers.size();

        costMatrix = new double[W][C];

        // ── Pass 1: find maximum values for normalisation ─────────────────────
        double maxDist = 0, maxTime = 0, maxCost = 0;

        for (int i = 0; i < W; i++) {
            for (int j = 0; j < C; j++) {
                DeliveryEdge edge = graph.getEdge(
                        warehouses.get(i).getId(),
                        customers.get(j).getId()
                );
                if (edge != null) {
                    maxDist = Math.max(maxDist, edge.getDistanceKm());
                    maxTime = Math.max(maxTime, edge.getEstimatedTimeHours());
                    maxCost = Math.max(maxCost, edge.getShippingCost());
                }
            }
        }

        // Guard against division by zero (in case all values are 0)
        if (maxDist == 0) maxDist = 1;
        if (maxTime == 0) maxTime = 1;
        if (maxCost == 0) maxCost = 1;

        // ── Pass 2: fill normalised cost matrix ───────────────────────────────
        final double BIG = 1e9; // penalty for impossible assignments (over capacity)

        for (int i = 0; i < W; i++) {
            Warehouse wh = warehouses.get(i);

            for (int j = 0; j < C; j++) {
                Customer     cust = customers.get(j);
                DeliveryEdge edge = graph.getEdge(wh.getId(), cust.getId());

                // If edge doesn't exist or warehouse is full, assign huge penalty
                if (edge == null || !wh.hasCapacity()) {
                    costMatrix[i][j] = BIG;
                    continue;
                }

                double pm       = cust.getPriority().getCostMultiplier();
                double normDist = edge.getDistanceKm()         / maxDist;
                double normTime = edge.getEstimatedTimeHours() / maxTime;
                double normCost = edge.getShippingCost()       / maxCost;

                costMatrix[i][j] = pm * (
                        WEIGHT_DISTANCE * normDist +
                        WEIGHT_TIME     * normTime +
                        WEIGHT_COST     * normCost
                );
            }
        }
    }

    // ── Utility: print matrices to console ───────────────────────────────────

    /**
     * Prints the adjacency matrix (distances) in a readable grid.
     * Useful for debugging — call this from Main.java to verify.
     */
    public void printAdjacencyMatrix() {
        System.out.println("\n── Adjacency Matrix (km) ──");
        System.out.printf("%-20s", "");
        customers.forEach(c -> System.out.printf("%-12s", c.getName().substring(0, Math.min(10, c.getName().length()))));
        System.out.println();

        for (int i = 0; i < warehouses.size(); i++) {
            System.out.printf("%-20s", warehouses.get(i).getName().substring(0, Math.min(18, warehouses.get(i).getName().length())));
            for (int j = 0; j < customers.size(); j++) {
                System.out.printf("%-12.1f", adjacencyMatrix[i][j]);
            }
            System.out.println();
        }
    }

    /**
     * Prints the cost matrix (normalised) in a readable grid.
     * Values between 0.0 (best) and ~3.0+ (worst/urgent).
     */
    public void printCostMatrix() {
        System.out.println("\n── Cost Matrix (normalised) ──");
        System.out.printf("%-20s", "");
        customers.forEach(c -> System.out.printf("%-12s", c.getName().substring(0, Math.min(10, c.getName().length()))));
        System.out.println();

        for (int i = 0; i < warehouses.size(); i++) {
            System.out.printf("%-20s", warehouses.get(i).getName().substring(0, Math.min(18, warehouses.get(i).getName().length())));
            for (int j = 0; j < customers.size(); j++) {
                System.out.printf("%-12.4f", costMatrix[i][j]);
            }
            System.out.println();
        }
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    /** Returns the cost matrix — pass this directly to HungarianAlgorithm. */
    public double[][] getCostMatrix()      { return costMatrix; }

    /** Returns the raw distance matrix in km. */
    public double[][] getAdjacencyMatrix() { return adjacencyMatrix; }

    /** Returns the fully built BipartiteGraph. */
    public BipartiteGraph getGraph()       { return graph; }

    /** Returns the ordered list of warehouses (same order as matrix rows). */
    public List<Warehouse> getWarehouses() { return warehouses; }

    /** Returns the ordered list of customers (same order as matrix columns). */
    public List<Customer> getCustomers()   { return customers; }

    /** Returns warehouse IDs in the same order as matrix rows. */
    public List<Integer> getWarehouseIds() {
        return warehouses.stream()
                .map(Warehouse::getId)
                .collect(Collectors.toList());
    }

    /** Returns customer IDs in the same order as matrix columns. */
    public List<Integer> getCustomerIds() {
        return customers.stream()
                .map(Customer::getId)
                .collect(Collectors.toList());
    }

    /** Returns number of warehouses (matrix rows). */
    public int getWarehouseCount() { return warehouses.size(); }

    /** Returns number of customers (matrix columns). */
    public int getCustomerCount()  { return customers.size(); }
}