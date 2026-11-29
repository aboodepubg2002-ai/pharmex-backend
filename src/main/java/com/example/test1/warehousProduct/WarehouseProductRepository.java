package com.example.test1.warehousProduct;

import com.example.test1.warehouse.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Legacy READ adapter only. All inventory writes now go through
 * WarehouseInventoryService, which determines warehouse ownership from JWT.
 */
@Repository
public interface WarehouseProductRepository extends JpaRepository<WarehouseProduct, UUID> {

    /**
     * Kept for existing callers, but intentionally filters archived listings
     * and inactive catalog products. Do not use this for warehouse stock editing.
     */
    @Deprecated
    @Query("""
        select wp from warehouse_product wp
        join fetch wp.product p
        where wp.wareHouse = :warehouse
          and wp.active = true and p.active = true
        order by p.nameAr asc, wp.id asc
        """)
    List<WarehouseProduct> findByWareHouse(@Param("warehouse") Warehouse warehouse);

    @Query("""
        select wp from warehouse_product wp
        join fetch wp.product p
        join fetch wp.wareHouse w
        where wp.id = :id
          and wp.active = true and p.active = true
        """)
    Optional<WarehouseProduct> findVisibleById(@Param("id") UUID id);
}
