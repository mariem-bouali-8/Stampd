package com.stampd.repository;

import java.util.List;
import java.util.Optional;

/**
 * Interface générique CRUD démontrant l'utilisation des génériques en Java.
 */
public interface Repository<T, ID> {
    void save(ID id, T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean existsById(ID id);

    void deleteById(ID id);

    int count();
}
