package com.stampd.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation en mémoire basée sur LinkedHashMap pour conserver l'ordre d'insertion
 * tout en garantissant un accès par clé en O(1).
 */
public class InMemoryRepository<T, ID> implements Repository<T, ID> {
    private final Map<ID, T> storage = new LinkedHashMap<>();

    @Override
    public void save(ID id, T entity) {
        storage.put(id, entity);
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<T> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public boolean existsById(ID id) {
        return storage.containsKey(id);
    }

    @Override
    public void deleteById(ID id) {
        storage.remove(id);
    }

    @Override
    public int count() {
        return storage.size();
    }
}
