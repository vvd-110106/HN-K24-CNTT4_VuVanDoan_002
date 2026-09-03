package vn.rikkei.exam.vehiclereservation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.rikkei.exam.vehiclereservation.model.ResourceInventory;
import vn.rikkei.exam.vehiclereservation.model.ResourceType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ResourceInventoryRepository extends JpaRepository<ResourceInventory, Long> {
    List<ResourceInventory> findByResourceType_ResourceCodeAndAvailableDateBetweenOrderByAvailableDateAsc(
            String resourceCode, LocalDate startDate, LocalDate endDate);

    Optional<ResourceInventory> findByResourceTypeAndAvailableDate(ResourceType resourceType, LocalDate availableDate);

    Optional<ResourceInventory> findByResourceType_ResourceCodeAndAvailableDate(String resourceCode, LocalDate availableDate);
}
