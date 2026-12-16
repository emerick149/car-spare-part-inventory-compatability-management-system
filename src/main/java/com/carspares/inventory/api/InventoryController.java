package com.carspares.inventory.api;

import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.model.VehicleCompatibility;
import com.carspares.inventory.repository.SparePartRepository;
import com.carspares.inventory.repository.VehicleCompatibilityRepository;
import com.carspares.inventory.repository.PartOrderItemRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InventoryController {
    private final SparePartRepository parts;
    private final VehicleCompatibilityRepository compatibilities;
    private final PartOrderItemRepository orderItems;

    public InventoryController(SparePartRepository parts, VehicleCompatibilityRepository compatibilities,
                               PartOrderItemRepository orderItems) {
        this.parts = parts;
        this.compatibilities = compatibilities;
        this.orderItems = orderItems;
    }

    @GetMapping("/parts")
    public List<PartResponse> getParts(@RequestParam(required = false) String search,
                                       @RequestParam(required = false) String category,
                                       @RequestParam(required = false) String stock) {
        String normalizedSearch = normalize(search);
        String normalizedCategory = normalize(category);
        String normalizedStock = normalize(stock);
        return parts.findAll().stream()
                .filter(part -> normalizedSearch == null || contains(part.getName(), normalizedSearch)
                        || contains(part.getSku(), normalizedSearch)
                        || contains(part.getBrand(), normalizedSearch)
                        || contains(part.getCategory(), normalizedSearch))
                .filter(part -> normalizedCategory == null || part.getCategory().equalsIgnoreCase(normalizedCategory))
                .filter(part -> normalizedStock == null
                        || ("low".equals(normalizedStock) && part.getQuantity() > 0
                        && part.getQuantity() <= part.getReorderLevel())
                        || ("out".equals(normalizedStock) && part.getQuantity() == 0)
                        || ("healthy".equals(normalizedStock) && part.getQuantity() > part.getReorderLevel()))
                .sorted((first, second) -> first.getName().compareToIgnoreCase(second.getName()))
                .map(PartResponse::from)
                .toList();
    }

    @GetMapping("/parts/{id}")
    public PartResponse getPart(@PathVariable Long id) {
        return PartResponse.from(findPart(id));
    }

    @PostMapping("/parts")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public PartResponse createPart(@Valid @RequestBody PartRequest request) {
        ensureUniqueSku(request.sku(), null);
        return PartResponse.from(parts.save(new SparePart(request.sku().trim(), request.name().trim(),
                request.category().trim(), request.brand().trim(), request.quantity(), request.reorderLevel(),
                request.unitPrice(), clean(request.shelfLocation()), clean(request.description()))));
    }

    @PutMapping("/parts/{id}")
    public PartResponse updatePart(@PathVariable Long id, @Valid @RequestBody PartRequest request) {
        SparePart part = findPart(id);
        ensureUniqueSku(request.sku(), id);
        part.update(request.sku().trim(), request.name().trim(), request.category().trim(),
                request.brand().trim(), request.quantity(), request.reorderLevel(), request.unitPrice(),
                clean(request.shelfLocation()), clean(request.description()));
        return PartResponse.from(parts.save(part));
    }

    @DeleteMapping("/parts/{id}")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePart(@PathVariable Long id) {
        SparePart part = findPart(id);
        if (!compatibilities.findByPartIdOrderByMakeAscModelAscYearFromAsc(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Remove this part's vehicle fitments before deleting the part.");
        }
        if (orderItems.existsByPartId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This part appears in an order and cannot be deleted.");
        }
        parts.delete(part);
    }

    @GetMapping("/compatibility")
    public List<CompatibilityResponse> getCompatibilities(@RequestParam(required = false) String search) {
        String normalizedSearch = normalize(search);
        return compatibilities.findAllByOrderByMakeAscModelAscYearFromAsc().stream()
                .filter(item -> normalizedSearch == null || contains(item.getMake(), normalizedSearch)
                        || contains(item.getModel(), normalizedSearch)
                        || contains(item.getPart().getName(), normalizedSearch)
                        || contains(item.getPart().getSku(), normalizedSearch))
                .map(CompatibilityResponse::from)
                .toList();
    }

    @GetMapping("/parts/{id}/compatibility")
    public List<CompatibilityResponse> getPartCompatibilities(@PathVariable Long id) {
        findPart(id);
        return compatibilities.findByPartIdOrderByMakeAscModelAscYearFromAsc(id).stream()
                .map(CompatibilityResponse::from)
                .toList();
    }

    @PostMapping("/parts/{id}/compatibility")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public CompatibilityResponse createCompatibility(@PathVariable Long id,
                                                       @Valid @RequestBody CompatibilityRequest request) {
        if (request.yearTo() < request.yearFrom()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The ending year must be the same as or later than the starting year.");
        }
        SparePart part = findPart(id);
        VehicleCompatibility compatibility = compatibilities.save(new VehicleCompatibility(part,
                request.make().trim(), request.model().trim(), request.yearFrom(), request.yearTo(),
                clean(request.engine())));
        return CompatibilityResponse.from(compatibility);
    }

    @DeleteMapping("/compatibility/{id}")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompatibility(@PathVariable Long id) {
        if (!compatibilities.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle fitment not found.");
        }
        compatibilities.deleteById(id);
    }

    @GetMapping("/dashboard")
    public Map<String, Object> getDashboard() {
        List<SparePart> allParts = parts.findAll();
        int totalUnits = allParts.stream().mapToInt(SparePart::getQuantity).sum();
        long lowStock = allParts.stream().filter(part -> part.getQuantity() <= part.getReorderLevel()).count();
        BigDecimal inventoryValue = allParts.stream()
                .map(part -> part.getUnitPrice().multiply(BigDecimal.valueOf(part.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Map.of(
                "totalParts", allParts.size(),
                "totalUnits", totalUnits,
                "lowStock", lowStock,
                "inventoryValue", inventoryValue,
                "compatibilityCount", compatibilities.count()
        );
    }

    @GetMapping("/categories")
    public List<String> getCategories() {
        return parts.findAll().stream().map(SparePart::getCategory).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private SparePart findPart(Long id) {
        return parts.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Spare part not found."));
    }

    private void ensureUniqueSku(String sku, Long excludedId) {
        parts.findBySkuIgnoreCase(sku.trim()).ifPresent(existing -> {
            if (!existing.getId().equals(excludedId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A spare part with this SKU already exists.");
            }
        });
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record PartResponse(Long id, String sku, String name, String category, String brand,
                               int quantity, int reorderLevel, BigDecimal unitPrice,
                               String shelfLocation, String description) {
        static PartResponse from(SparePart part) {
            return new PartResponse(part.getId(), part.getSku(), part.getName(), part.getCategory(),
                    part.getBrand(), part.getQuantity(), part.getReorderLevel(), part.getUnitPrice(),
                    part.getShelfLocation(), part.getDescription());
        }
    }

    public record CompatibilityResponse(Long id, Long partId, String partName, String sku,
                                         String make, String model, int yearFrom, int yearTo, String engine) {
        static CompatibilityResponse from(VehicleCompatibility compatibility) {
            return new CompatibilityResponse(compatibility.getId(), compatibility.getPart().getId(),
                    compatibility.getPart().getName(), compatibility.getPart().getSku(),
                    compatibility.getMake(), compatibility.getModel(), compatibility.getYearFrom(),
                    compatibility.getYearTo(), compatibility.getEngine());
        }
    }
}
