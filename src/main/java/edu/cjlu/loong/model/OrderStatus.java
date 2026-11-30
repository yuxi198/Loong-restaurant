package edu.cjlu.loong.model;

public enum OrderStatus {
    DRAFT, PENDING, PREPARING, READY, SERVED, PAID;
    public OrderStatus next() {
        if (this == PAID) throw new IllegalArgumentException("A paid order cannot change status.");
        return values()[ordinal() + 1];
    }
}
