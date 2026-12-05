package com.revature.lms.course.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "category", schema = "monolith")

public class Category {
    //represents DB entity
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "description")
    private String description;

    public Category() {
    }

    public Category(String name, String description) {
        this.name = name;
        this.description = description;
    }

    //----------------------------------------------------------------------------------------------------------------------
    public String getName() {
        return name;
    }
    public Long getId(){return id;}
    public String getDescription() {
        return description;
    }
    //----------------------------------------------------------------------------------------------------------------------
    public void setName(String name) {
        this.name = name;
    }
    public void setId(Long id) {
        this.id = id;
    }
    public void setDescription(String description) {
        this.description = description;
    }
}
