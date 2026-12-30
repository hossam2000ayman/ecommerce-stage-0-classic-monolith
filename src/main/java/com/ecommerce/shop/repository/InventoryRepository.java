package com.ecommerce.shop.repository;

import java.util.Collection;
import java.util.List;

import com.ecommerce.shop.domain.Inventory;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

	/**
	 * {@code SELECT ... FOR UPDATE}: a second buyer waits here until the first commits or rolls back,
	 * then reads the new quantity. Everyone locks in product id order, so two carts holding the same
	 * products in a different order can't deadlock.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Inventory i where i.productId in :productIds order by i.productId")
	List<Inventory> lockAll(Collection<Long> productIds);

}
