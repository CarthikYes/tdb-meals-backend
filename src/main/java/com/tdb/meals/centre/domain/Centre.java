package com.tdb.meals.centre.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pilgrim centre or temple guest house operating vegetarian dining halls.
 */
@Entity
@Table(name = "centres")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Centre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 150)
    private String location;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Centre(String code, String name, String location, Instant createdAt) {
        this.code = code;
        this.name = name;
        this.location = location;
        this.createdAt = createdAt;
    }
}
