package com.fishbowl.spending.category;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A spending category. The list is shared by all users and seeded by the database migrations. */
@Entity
@Table(name = "categories")
public class Category {

    @Id
    private Long id;

    private String name;

    private int sortOrder;

    protected Category() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
