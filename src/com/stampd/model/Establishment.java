package com.stampd.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Représente un établissement partenaire (café, salon de thé ou restaurant).
 */
public class Establishment {
    private final String id;
    private String name;
    private String category;
    private String city;
    private final List<Reward> rewards = new ArrayList<>();

    public Establishment(String id, String name, String category, String city) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.city = city;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public void addReward(Reward reward) {
        rewards.add(reward);
    }

    public List<Reward> getRewards() {
        return Collections.unmodifiableList(rewards);
    }
}
