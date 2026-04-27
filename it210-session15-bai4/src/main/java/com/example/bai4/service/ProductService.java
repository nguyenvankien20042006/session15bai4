package com.example.bai4.service;

import com.example.bai4.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public int updatePriceByCategory(String categoryName, double discountPercentage) {
        // Kiểm tra mã giảm giá
        if (discountPercentage < 0 || discountPercentage > 100) {
            throw new IllegalArgumentException("Phần trăm giảm giá phải từ 0 đến 100");
        }

        // Validate categoryName
        if (categoryName == null || categoryName.trim().isEmpty()) {
            throw new IllegalArgumentException("Tên danh mục không được để trống");
        } else {
            categoryName = categoryName.trim();
        }

        //Kiểm tra xem danh mục có sản phaamr nào không
        long count = productRepository
                .countByCategoryAndStatus(categoryName, "active");

        if (count == 0) {
            throw new RuntimeException("Không tìm thấy sản phẩm nào để cập nhật");
        }

        // Update
        int updatedRows = productRepository.updatePriceByCategory(
                categoryName,
                "active",
                discountPercentage
        );

        return updatedRows;
    }
}
