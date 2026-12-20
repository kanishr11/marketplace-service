package com.marketplace.category.repository;

import com.marketplace.category.entity.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

	boolean existsBySlug(String slug);

	Optional<Category> findBySlug(String slug);

	List<Category> findByActiveTrueOrderByNameAsc();
}
