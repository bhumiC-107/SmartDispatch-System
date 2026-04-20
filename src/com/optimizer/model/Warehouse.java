package com.optimizer.model;

public class Warehouse {
    public int id;
    public double x, y;
    public int capacity;

    public Warehouse(int id, double x, double y, int capacity) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.capacity = capacity;
    }
}