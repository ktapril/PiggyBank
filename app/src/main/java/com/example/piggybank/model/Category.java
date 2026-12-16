package com.example.piggybank.model;

public class Category {

    private final long id;
    private final String name;
    private final String colorHex;

    public Category(long id, String name, String colorHex) {
        this.id = id;
        this.name = name;
        this.colorHex = colorHex;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getColorHex() {
        return colorHex;
    }
}