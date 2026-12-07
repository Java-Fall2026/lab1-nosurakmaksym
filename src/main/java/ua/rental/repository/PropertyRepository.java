package ua.rental.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.rental.model.Property;
import ua.rental.model.PropertyType;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class PropertyRepository extends GenericRepository<Property> {

    private static final Logger log = LoggerFactory.getLogger(PropertyRepository.class);

    public PropertyRepository() {
        super(Property.class, Property::getCadastralNumber);
    }

    
    public List<Property> findAllSortedByRentAsc() {
        return findAllSorted("monthlyRent ASC", Comparator.comparingDouble(Property::getMonthlyRent));
    }

    public List<Property> findAllSortedByTypeAndRentDesc() {
        Comparator<Property> comparator = Comparator
                .comparing(Property::getType, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Comparator.comparingDouble(Property::getMonthlyRent).reversed());
        return findAllSorted("type ASC, monthlyRent DESC", comparator);
    }

    
    public List<Property> findByAddressContaining(String fragment) {
        if (fragment == null || fragment.isBlank()) {
            throw new IllegalArgumentException("Address search fragment must not be blank");
        }
        String query = fragment.toLowerCase(Locale.ROOT);
        List<Property> results = stream()
                .filter(p -> p.getAddress().toLowerCase(Locale.ROOT).contains(query))
                .sorted()
                .toList();
        logSearchResult("address contains '" + fragment + "'", results.size());
        return results;
    }

    public List<Property> findByRentRange(double minRent, double maxRent) {
        if (minRent > maxRent) {
            throw new IllegalArgumentException("minRent must not exceed maxRent");
        }
        List<Property> results = stream()
                .filter(p -> Double.compare(p.getMonthlyRent(), minRent) >= 0
                        && Double.compare(p.getMonthlyRent(), maxRent) <= 0)
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent))
                .toList();
        logSearchResult("monthlyRent in [" + minRent + ", " + maxRent + "]", results.size());
        return results;
    }

    public List<Property> findByTypeAndMaxRent(PropertyType type, double maxRent) {
        if (type == null) {
            throw new IllegalArgumentException("PropertyType must not be null");
        }
        List<Property> results = stream()
                .filter(p -> p.getType() == type)
                .filter(p -> Double.compare(p.getMonthlyRent(), maxRent) <= 0)
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent))
                .toList();
        logSearchResult("type=" + type + " AND monthlyRent <= " + maxRent, results.size());
        return results;
    }

    public List<Property> findTopCheapestProperties(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        List<Property> results = stream()
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent))
                .limit(limit)
                .toList();
        logSearchResult("top " + limit + " cheapest properties", results.size());
        return results;
    }

    public List<String> findDistinctAddressesByType(PropertyType type) {
        if (type == null) {
            throw new IllegalArgumentException("PropertyType must not be null");
        }
        List<String> addresses = stream()
                .filter(p -> p.getType() == type)
                .map(Property::getAddress)
                .distinct()
                .sorted()
                .toList();
        logSearchResult("distinct addresses for type=" + type, addresses.size());
        return addresses;
    }

    public Optional<Property> findFirstByAddressContaining(String fragment) {
        if (fragment == null || fragment.isBlank()) {
            throw new IllegalArgumentException("Address search fragment must not be blank");
        }
        String query = fragment.toLowerCase(Locale.ROOT);
        Optional<Property> found = stream()
                .filter(p -> p.getAddress().toLowerCase(Locale.ROOT).contains(query))
                .findFirst();
        logSingleSearchResult("first property with address containing '" + fragment + "'", found.isPresent());
        return found;
    }

    
    public Map<PropertyType, List<Property>> groupByType() {
        Map<PropertyType, List<Property>> grouped = stream()
                .collect(Collectors.groupingBy(Property::getType));
        log.info("Grouped {} properties into {} type group(s)", size(), grouped.size());
        return grouped;
    }

    public Map<PropertyType, Double> averageRentByType() {
        Map<PropertyType, Double> averages = stream()
                .collect(Collectors.groupingBy(
                        Property::getType,
                        Collectors.averagingDouble(Property::getMonthlyRent)
                ));
        log.info("Calculated average rent across {} property type group(s)", averages.size());
        return averages;
    }

    public double calculateTotalMonthlyRent() {
        double total = stream()
                .map(Property::getMonthlyRent)
                .reduce(0.0, Double::sum);
        log.info("Aggregated total monthly rent: {}", total);
        return total;
    }

    private void logSearchResult(String criterion, int count) {
        if (count == 0) {
            log.warn("Search in {} repository by [{}] found 0 items", getEntityTypeName(), criterion);
        } else {
            log.info("Search in {} repository by [{}] found {} item(s)", getEntityTypeName(), criterion, count);
        }
    }

    private void logSingleSearchResult(String criterion, boolean found) {
        if (found) {
            log.info("Single-item search in {} repository by [{}] found a match", getEntityTypeName(), criterion);
        } else {
            log.warn("Single-item search in {} repository by [{}] found no match", getEntityTypeName(), criterion);
        }
    }
}