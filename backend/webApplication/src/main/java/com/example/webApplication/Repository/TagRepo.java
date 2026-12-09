package com.example.webApplication.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.example.webApplication.Entity.Tag;

public interface TagRepo extends JpaRepository<Tag, Long>, JpaSpecificationExecutor<Tag> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCaseAndIdNot(String slug, long id);

    Optional<Tag> findBySlugIgnoreCase(String slug);
}
