package com.senura.smart_grocery_finder.service;

import com.senura.smart_grocery_finder.dto.StorePriceRequest;
import com.senura.smart_grocery_finder.dto.StorePriceResponse;
import com.senura.smart_grocery_finder.entity.Item;
import com.senura.smart_grocery_finder.entity.Shop;
import com.senura.smart_grocery_finder.entity.StoreProduct;
import com.senura.smart_grocery_finder.exception.BadRequestException;
import com.senura.smart_grocery_finder.exception.ResourceNotFoundException;
import com.senura.smart_grocery_finder.repository.ItemRepository;
import com.senura.smart_grocery_finder.repository.ShopRepository;
import com.senura.smart_grocery_finder.repository.StoreProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StorePriceService {

    private final StoreProductRepository storeProductRepository;
    private final ShopRepository shopRepository;
    private final ItemRepository itemRepository;

    public List<StorePriceResponse> getAllPrices(Long storeId, Long productId) {
        List<StoreProduct> list;
        if (storeId != null && productId != null) {
            list = storeProductRepository.findByStoreIdAndProductId(storeId, productId)
                    .map(List::of)
                    .orElse(List.of());
        } else if (storeId != null) {
            list = storeProductRepository.findByStoreIdOrderByProductNameAsc(storeId);
        } else if (productId != null) {
            list = storeProductRepository.findByProductIdOrderByPriceAsc(productId);
        } else {
            list = storeProductRepository.findAll();
        }
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional
    public StorePriceResponse upsertPrice(StorePriceRequest request) {
        Shop store = shopRepository.findById(request.getStoreId())
                .orElseThrow(() -> new ResourceNotFoundException("Store not found with id: " + request.getStoreId()));
        Item product = itemRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + request.getProductId()));

        if (request.getMrp() != null && request.getMrp().compareTo(request.getPrice()) < 0) {
            throw new BadRequestException("MRP cannot be lower than the selling price");
        }

        StoreProduct sp = storeProductRepository.findByStoreIdAndProductId(store.getId(), product.getId())
                .orElseGet(StoreProduct::new);
        sp.setStore(store);
        sp.setProduct(product);
        sp.setPrice(request.getPrice());
        sp.setMrp(request.getMrp() != null ? request.getMrp() : request.getPrice());
        sp.setInStock(request.isInStock() && request.getStockQuantity() > 0);
        sp.setStockQuantity(request.getStockQuantity());

        // Keep legacy shop_items mapping in sync
        if (sp.isInStock()) {
            store.getItems().add(product);
            shopRepository.save(store);
        }

        return toResponse(storeProductRepository.save(sp));
    }

    @Transactional
    public StorePriceResponse updatePrice(Long id, StorePriceRequest request) {
        StoreProduct sp = storeProductRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Price record not found with id: " + id));
        if (request.getMrp() != null && request.getMrp().compareTo(request.getPrice()) < 0) {
            throw new BadRequestException("MRP cannot be lower than the selling price");
        }
        sp.setPrice(request.getPrice());
        if (request.getMrp() != null) {
            sp.setMrp(request.getMrp());
        }
        sp.setInStock(request.isInStock() && request.getStockQuantity() > 0);
        sp.setStockQuantity(request.getStockQuantity());
        return toResponse(storeProductRepository.save(sp));
    }

    @Transactional
    public void deletePrice(Long id) {
        StoreProduct sp = storeProductRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Price record not found with id: " + id));
        storeProductRepository.delete(sp);
    }

    public StorePriceResponse toResponse(StoreProduct sp) {
        Item p = sp.getProduct();
        Shop s = sp.getStore();
        return StorePriceResponse.builder()
                .id(sp.getId())
                .storeId(s.getId())
                .storeName(s.getName())
                .storeLocality(s.getLocality())
                .productId(p.getId())
                .productName(p.getName())
                .unitSize(p.getUnitSize())
                .brand(p.getBrand())
                .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                .imageUrl(p.getImageUrl())
                .price(sp.getPrice())
                .mrp(sp.getMrp())
                .inStock(sp.isInStock())
                .stockQuantity(sp.getStockQuantity())
                .lastUpdated(sp.getLastUpdated())
                .build();
    }
}
