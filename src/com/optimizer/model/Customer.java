package com.optimizer.model;

public class Customer {
    public int id;
    public double x, y;
    public int demand;

    public Customer(int id, double x, double y, int demand) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.demand = demand;
    }
}