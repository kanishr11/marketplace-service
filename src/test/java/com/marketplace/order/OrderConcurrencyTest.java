package com.marketplace.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.cart.entity.Cart;
import com.marketplace.cart.entity.CartItem;
import com.marketplace.cart.repository.CartItemRepository;
import com.marketplace.cart.repository.CartRepository;
import com.marketplace.catalogue.entity.Product;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductRepository;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.category.entity.Category;
import com.marketplace.category.repository.CategoryRepository;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.security.AuthUser;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.order.dto.PlaceOrderRequest;
import com.marketplace.order.service.OrderService;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserAddress;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.UserAddressRepository;
import com.marketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("dev")
class OrderConcurrencyTest {

	@Autowired
	private OrderService orderService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UserAddressRepository addressRepository;

	@Autowired
	private SellerProfileRepository sellerProfileRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private ProductVariantRepository variantRepository;

	@Autowired
	private ProductInventoryRepository inventoryRepository;

	@Autowired
	private CartRepository cartRepository;

	@Autowired
	private CartItemRepository cartItemRepository;

	@Test
	void twoCustomersOrderLastUnitSimultaneouslyOnlyOneSucceeds() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);

		User sellerUser = saveUser("ord-seller-" + suffix + "@example.com");
		SellerProfile seller = new SellerProfile();
		seller.setUser(sellerUser);
		seller.setStoreName("Ord Store " + suffix);
		seller.setStoreSlug("ord-store-" + suffix);
		seller.setBusinessName("Ord Biz " + suffix);
		seller.setStatus(SellerStatus.APPROVED);
		seller = sellerProfileRepository.save(seller);

		Category category = new Category();
		category.setName("Ord Cat " + suffix);
		category.setSlug("ord-cat-" + suffix);
		category = categoryRepository.save(category);

		Product product = new Product();
		product.setSellerProfile(seller);
		product.setCategory(category);
		product.setTitle("Last Unit Order Product " + suffix);
		product.setSlug("ord-last-unit-" + suffix);
		product.setStatus(ProductStatus.ACTIVE);
		product = productRepository.save(product);

		ProductVariant variant = new ProductVariant();
		variant.setProduct(product);
		variant.setSku("ORD-SKU-" + suffix.toUpperCase());
		variant.setTitle("Default");
		variant.setPrice(new BigDecimal("499.00"));
		variant = variantRepository.save(variant);

		ProductInventory inventory = new ProductInventory();
		inventory.setVariant(variant);
		inventory.setQuantityOnHand(1);
		inventory.setQuantityReserved(0);
		inventory.setLowStockThreshold(1);
		inventoryRepository.save(inventory);

		User customer1 = saveUser("ord-c1-" + suffix + "@example.com");
		User customer2 = saveUser("ord-c2-" + suffix + "@example.com");
		UserAddress addr1 = saveAddress(customer1, "Customer One");
		UserAddress addr2 = saveAddress(customer2, "Customer Two");
		seedCart(customer1, variant);
		seedCart(customer2, variant);

		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger successes = new AtomicInteger();
		AtomicInteger conflicts = new AtomicInteger();

		List<Buyer> buyers = List.of(
				new Buyer(customer1, addr1.getId()),
				new Buyer(customer2, addr2.getId())
		);
		try {
			List<? extends Future<?>> futures = buyers.stream()
					.map(buyer -> executor.submit(() -> {
						ready.countDown();
						try {
							start.await();
							SecurityContext ctx = SecurityContextHolder.createEmptyContext();
							ctx.setAuthentication(new UsernamePasswordAuthenticationToken(
									new AuthUser(buyer.user().getId(), buyer.user().getEmail(), Set.of("CUSTOMER"), buyer.user().getTokenVersion()),
									null,
									List.of()
							));
							SecurityContextHolder.setContext(ctx);
							orderService.placeOrder(new PlaceOrderRequest(buyer.addressId()));
							successes.incrementAndGet();
						} catch (ConflictException ex) {
							assertThat(ex.getCode()).isEqualTo("INSUFFICIENT_STOCK");
							conflicts.incrementAndGet();
						} catch (InterruptedException ex) {
							Thread.currentThread().interrupt();
							throw new RuntimeException(ex);
						} finally {
							SecurityContextHolder.clearContext();
						}
					}))
					.toList();

			ready.await();
			start.countDown();
			for (Future<?> f : futures) {
				f.get();
			}
		} finally {
			executor.shutdownNow();
		}

		assertThat(successes.get()).isEqualTo(1);
		assertThat(conflicts.get()).isEqualTo(1);

		ProductInventory after = inventoryRepository.findByVariantId(variant.getId()).orElseThrow();
		assertThat(after.getQuantityOnHand()).isEqualTo(1);
		assertThat(after.getQuantityReserved()).isEqualTo(1);
		assertThat(after.getAvailableQuantity()).isZero();
	}

	private User saveUser(String email) {
		User u = new User();
		u.setEmail(email);
		u.setFullName("Test User");
		u.setPasswordHash("hashed");
		u.setStatus(UserStatus.ACTIVE);
		return userRepository.save(u);
	}

	private UserAddress saveAddress(User user, String name) {
		UserAddress a = new UserAddress();
		a.setUser(user);
		a.setFullName(name);
		a.setPhone("+919876543210");
		a.setLine1("123 Market St");
		a.setCity("Bengaluru");
		a.setState("KA");
		a.setPostalCode("560001");
		a.setCountry("IN");
		return addressRepository.save(a);
	}

	private void seedCart(User user, ProductVariant variant) {
		Cart cart = new Cart();
		cart.setUser(user);
		cart = cartRepository.save(cart);
		CartItem item = new CartItem();
		item.setCart(cart);
		item.setVariant(variant);
		item.setQuantity(1);
		cartItemRepository.save(item);
	}

	private record Buyer(User user, UUID addressId) {
	}
}
