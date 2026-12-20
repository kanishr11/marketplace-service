package com.marketplace.category.repository;

import com.marketplace.category.entity.Brand;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BrandRepository extends JpaRepository<Brand, UUID> {

	boolean existsBySlug(String slug);

	boolean existsByNameIgnoreCase(String name);

	List<Brand> findByActiveTrueOrderByNameAsc();
}
