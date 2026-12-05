package ua.rental.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.rental.model.ContractStatus;
import ua.rental.model.LeaseContract;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;


public class LeaseContractRepository extends GenericRepository<LeaseContract> {

    private static final Logger log = LoggerFactory.getLogger(LeaseContractRepository.class);

    public LeaseContractRepository() {
        super(LeaseContract.class, LeaseContract::getContractNumber);
    }

    
    public List<LeaseContract> findAllSortedByDepositDesc() {
        return findAllSorted(
                "depositAmount DESC",
                Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed()
        );
    }

    public List<LeaseContract> findAllSortedByStatusAndStartDate() {
        Comparator<LeaseContract> comparator = Comparator
                .comparing(LeaseContract::getStatus, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(LeaseContract::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(c -> c.getTenantName().toLowerCase(Locale.ROOT));
        return findAllSorted("status ASC, startDate ASC, tenantName ASC", comparator);
    }

    
    public List<LeaseContract> findByTenantNameContaining(String fragment) {
        if (fragment == null || fragment.isBlank()) {
            throw new IllegalArgumentException("Tenant search fragment must not be blank");
        }
        String query = fragment.toLowerCase(Locale.ROOT);
        List<LeaseContract> results = stream()
                .filter(c -> c.getTenantName().toLowerCase(Locale.ROOT).contains(query))
                .sorted()
                .toList();
        logSearchResult("tenantName contains '" + fragment + "'", results.size());
        return results;
    }

    public List<LeaseContract> findByStartDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid start date range");
        }
        List<LeaseContract> results = stream()
                .filter(c -> !c.getStartDate().isBefore(from) && !c.getStartDate().isAfter(to))
                .sorted(Comparator.comparing(LeaseContract::getStartDate))
                .toList();
        logSearchResult("startDate in [" + from + ", " + to + "]", results.size());
        return results;
    }

    public List<LeaseContract> findByStatusAndMinDeposit(ContractStatus status, double minDeposit) {
        if (status == null) {
            throw new IllegalArgumentException("ContractStatus must not be null");
        }
        List<LeaseContract> results = stream()
                .filter(c -> c.getStatus() == status)
                .filter(c -> Double.compare(c.getDepositAmount(), minDeposit) >= 0)
                .sorted(Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed())
                .toList();
        logSearchResult("status=" + status + " AND depositAmount >= " + minDeposit, results.size());
        return results;
    }

    public List<String> findDistinctTenantNamesByStatus(ContractStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("ContractStatus must not be null");
        }
        List<String> tenants = stream()
                .filter(c -> c.getStatus() == status)
                .map(LeaseContract::getTenantName)
                .distinct()
                .sorted()
                .toList();
        logSearchResult("distinct tenants for status=" + status, tenants.size());
        return tenants;
    }

    public Optional<LeaseContract> findFirstByTenantName(String tenantName) {
        if (tenantName == null || tenantName.isBlank()) {
            throw new IllegalArgumentException("Tenant name must not be blank");
        }
        Optional<LeaseContract> found = stream()
                .filter(c -> c.getTenantName().equalsIgnoreCase(tenantName.trim()))
                .findFirst();
        logSingleSearchResult("first contract for tenant '" + tenantName + "'", found.isPresent());
        return found;
    }

    
    public Map<ContractStatus, List<LeaseContract>> groupByStatus() {
        Map<ContractStatus, List<LeaseContract>> grouped = stream()
                .collect(Collectors.groupingBy(LeaseContract::getStatus));
        log.info("Grouped {} contracts into {} status group(s)", size(), grouped.size());
        return grouped;
    }

    public Map<ContractStatus, Long> countByStatus() {
        Map<ContractStatus, Long> counts = stream()
                .collect(Collectors.groupingBy(LeaseContract::getStatus, Collectors.counting()));
        log.info("Counted contracts across {} status group(s)", counts.size());
        return counts;
    }

    public double calculateTotalDeposit() {
        double total = stream()
                .map(LeaseContract::getDepositAmount)
                .reduce(0.0, Double::sum);
        log.info("Aggregated total deposit amount: {}", total);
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