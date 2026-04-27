package com.example.bai4.repository;

import com.example.bai4.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    long countByCategoryAndStatus(String category, String status);

    @Modifying
    @Query("""
                UPDATE Product p
                SET p.price = p.price - (p.price * :discount / 100)
                WHERE p.category = :categoryName
                AND p.status = :status
            """)
    int updatePriceByCategory(
            @Param("category") String category,
            @Param("status") String status,
            @Param("discount") double discount
    );

}
