package com.smartparking.model;

public class User {

    private static int counter = 0;

    private final String userId;
    private final String name;
    private final String phone;

    public User(String name) {
        this(name, "N/A");
    }

    public User(String name, String phone) {
        this.userId = String.format("U%03d", nextId());
        this.name = name;
        this.phone = phone;
    }

    private static synchronized int nextId() {
        return ++counter;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    @Override
    public String toString() {
        return name + "(" + userId + ")";
    }
}
