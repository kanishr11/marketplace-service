package com.marketplace.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.catalogue.entity.Product;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductRepository;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.category.entity.Category;
import com.marketplace.category.repository.CategoryRepository;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.inventory.entity.MovementType;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.InventoryMovementRepository;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.inventory.service.InventoryService;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("dev")
class InventoryConcurrencyTest {

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private ProductInventoryRepository inventoryRepository;

	@Autowired
	private InventoryMovementRepository movementRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private SellerProfileRepository sellerProfileRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private ProductVariantRepository variantRepository;

	@Test
	void tenThreadsReserveLastSingleUnitOnlyOneSucceeds() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);

		User user = new User();
		user.setEmail("inv-test-" + suffix + "@example.com");
		user.setFullName("Inventory Seller");
		user.setPasswordHash("hashed");
		user.setStatus(UserStatus.ACTIVE);
		user = userRepository.save(user);

		SellerProfile seller = new SellerProfile();
		seller.setUser(user);
		seller.setStoreName("Store " + suffix);
		seller.setStoreSlug("store-" + suffix);
		seller.setBusinessName("Biz " + suffix);
		seller.setStatus(SellerStatus.APPROVED);
		seller = sellerProfileRepository.save(seller);

		Category category = new Category();
		category.setName("Cat " + suffix);
		category.setSlug("cat-" + suffix);
		category = categoryRepository.save(category);

		Product product = new Product();
		product.setSellerProfile(seller);
		product.setCategory(category);
		product.setTitle("Last Unit Product " + suffix);
		product.setSlug("last-unit-" + suffix);
		product.setStatus(ProductStatus.ACTIVE);
		product = productRepository.save(product);

		ProductVariant variant = new ProductVariant();
		variant.setProduct(product);
		variant.setSku("SKU-" + suffix.toUpperCase());
		variant.setTitle("Default");
		variant.setPrice(new BigDecimal("999.00"));
		variant = variantRepository.save(variant);

		ProductInventory inventory = new ProductInventory();
		inventory.setVariant(variant);
		inventory.setQuantityOnHand(1);
		inventory.setQuantityReserved(0);
		inventory.setLowStockThreshold(1);
		inventoryRepository.save(inventory);

		UUID variantId = variant.getId();
		int threads = 10;
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		CountDownLatch ready = new CountDownLatch(threads);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger successes = new AtomicInteger();
		AtomicInteger failures = new AtomicInteger();

		List<Future<?>> futures = new ArrayList<>();
		try {
			for (int i = 0; i < threads; i++) {
				int idx = i;
				futures.add(executor.submit(() -> {
					ready.countDown();
					try {
						start.await();
						inventoryService.reserve(
								variantId,
								1,
								"order-attempt-" + idx,
								Instant.now().plus(Duration.ofMinutes(15))
						);
						successes.incrementAndGet();
					} catch (BusinessRuleException ex) {
						failures.incrementAndGet();
					} catch (InterruptedException ex) {
						Thread.currentThread().interrupt();
						throw new RuntimeException(ex);
					}
				}));
			}

			ready.await();
			start.countDown();
			for (Future<?> f : futures) {
				f.get();
			}
		} finally {
			executor.shutdownNow();
		}

		assertThat(successes.get()).isEqualTo(1);
		assertThat(failures.get()).isEqualTo(9);

		ProductInventory after = inventoryRepository.findByVariantId(variantId).orElseThrow();
		assertThat(after.getQuantityOnHand()).isEqualTo(1);
		assertThat(after.getQuantityReserved()).isEqualTo(1);
		assertThat(after.getAvailableQuantity()).isZero();

		long reserveMovements = movementRepository.findByVariantIdOrderByCreatedAtDesc(variantId).stream()
				.filter(m -> m.getType() == MovementType.RESERVE)
				.count();
		assertThat(reserveMovements).isEqualTo(1);
	}
}
