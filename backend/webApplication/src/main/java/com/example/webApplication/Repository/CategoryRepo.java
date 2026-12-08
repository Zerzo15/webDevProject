package com.example.webApplication.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Entity.Category;

public interface CategoryRepo extends JpaRepository<Category, Long>, JpaSpecificationExecutor<Category> {

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCaseAndIdNot(String slug, long id);

    long countByParent_Id(long parentId);

    /** Counts children including soft-deleted ones, which still block a purge. */
    @Query(value = "SELECT COUNT(*) FROM categories WHERE parent_id = :parentId", nativeQuery = true)
    long countAllByParentIdIncludingDeleted(@Param("parentId") Long parentId);

    /** Trash listing: soft-deleted rows are hidden by @SQLRestriction, so use native SQL. */
    @Query(value = """
        SELECT * FROM categories
        WHERE deleted_at IS NOT NULL
          AND (:keyword IS NULL OR
               LOWER(name) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(slug) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(description) LIKE CONCAT('%', :keyword, '%'))
        ORDER BY deleted_at DESC
        """, nativeQuery = true)
    List<Category> findDeletedCategories(@Param("keyword") String keyword);

    @Query(value = """
        SELECT * FROM categories
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    Optional<Category> findDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = """
        UPDATE categories
        SET deleted_at = NULL, deleted_by = NULL
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    int restoreDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM categories WHERE id = :id", nativeQuery = true)
    int hardDeleteById(@Param("id") Long id);
}
