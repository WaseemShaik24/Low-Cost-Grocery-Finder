package com.senura.smart_grocery_finder.repository;

import com.senura.smart_grocery_finder.entity.LocationCache;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LocationCacheRepository extends JpaRepository<LocationCache, Long> {
    Optional<LocationCache> findByPincode(String pincode);
}
