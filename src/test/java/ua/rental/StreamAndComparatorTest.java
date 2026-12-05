package ua.rental;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.rental.model.ContractStatus;
import ua.rental.model.Landlord;
import ua.rental.model.LeaseContract;
import ua.rental.model.Property;
import ua.rental.model.PropertyType;
import ua.rental.repository.LeaseContractRepository;
import ua.rental.repository.PropertyRepository;
import ua.rental.repository.SortOrder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StreamAndComparatorTest {

    private Landlord landlord;
    private PropertyRepository propertyRepo;
    private LeaseContractRepository contractRepo;

    private Property p1;
    private Property p2;
    private Property p3;

    private LeaseContract c1;
    private LeaseContract c2;
    private LeaseContract c3;

    @BeforeEach
    void setUp() {
        landlord = new Landlord("1234567890", "Іван Петренко", "+380501234567");
        propertyRepo = new PropertyRepository();
        contractRepo = new LeaseContractRepository();

        p1 = Property.of("CAD-73-300", "м. Чернівці, вул. Головна, 10", landlord, PropertyType.APARTMENT, 15000.75);
        p2 = Property.of("CAD-73-100", "м. Чернівці, вул. Садова, 5", landlord, PropertyType.COMMERCIAL, 25000.00);
        p3 = Property.of("CAD-73-200", "м. Коломия, вул. Мазепи, 12", landlord, PropertyType.APARTMENT, 15000.25);

        propertyRepo.addAll(List.of(p1, p2, p3));

        c1 = new LeaseContract("CNT-2026-03", p1, "Олена Коваль", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 9, 1), 16000.0, ContractStatus.ACTIVE);
        c2 = new LeaseContract("CNT-2026-01", p2, "Андрій Бойко", LocalDate.of(2026, 1, 10), LocalDate.of(2026, 12, 10), 26000.0, ContractStatus.ACTIVE);
        c3 = new LeaseContract("CNT-2026-02", p3, "Олена Коваль", LocalDate.of(2026, 2, 15), LocalDate.of(2026, 8, 15), 17000.0, ContractStatus.ACTIVE);

        contractRepo.addAll(List.of(c1, c2, c3));
    }

    @Test
    @DisplayName("Natural order via Collections.sort orders properties by cadastral number")
    void naturalOrderCollectionsSort() {
        List<Property> list = new ArrayList<>(propertyRepo.findAll());
        Collections.sort(list);

        assertEquals(List.of(p2, p3, p1), list);
    }

    @Test
    @DisplayName("Multi-level comparator orders items with equal first key by second key descending")
    void multiLevelComparatorTest() {
        List<Property> sorted = propertyRepo.findAllSortedByTypeAndRentDesc();

        // APARTMENT (p1: 15000.75, p3: 15000.25) before COMMERCIAL (p2: 25000.00)
        assertEquals(List.of(p1, p3, p2), sorted);
    }

    @Test
    @DisplayName("findAllSortedByIdentity in ASC and DESC produces mutually reversed lists")
    void sortedByIdentityAscAndDescAreReversed() {
        List<Property> asc = propertyRepo.findAllSortedByIdentity(SortOrder.ASC);
        List<Property> desc = propertyRepo.findAllSortedByIdentity(SortOrder.DESC);

        assertEquals(List.of(p2, p3, p1), asc);
        assertEquals(asc.reversed(), desc);
    }

    @Test
    @DisplayName("Properties differing in rent by less than 1.0 are sorted accurately")
    void fractionalPriceDifferenceSorting() {
        List<Property> sortedByRent = propertyRepo.findAllSortedByRentAsc();

        // 15000.25 (p3) < 15000.75 (p1) < 25000.00 (p2)
        assertEquals(List.of(p3, p1, p2), sortedByRent);
    }

    @Test
    @DisplayName("TreeSet with comparator inconsistent with equals treats equal-key elements as duplicates")
    void treeSetWithCustomComparatorTreatsEqualKeysAsDuplicates() {
        Set<Property> setByType = new TreeSet<>(Comparator.comparing(Property::getType));
        setByType.add(p1); // APARTMENT
        setByType.add(p3); // different cadastralNumber, same APARTMENT type

        assertNotEquals(p1, p3);
        assertEquals(1, setByType.size());
    }

    @Test
    @DisplayName("Range search excludes out-of-bounds values")
    void rangeSearchExcludesOutOfBounds() {
        List<Property> inRange = propertyRepo.findByRentRange(15000.00, 16000.00);

        assertEquals(List.of(p3, p1), inRange);
        assertFalse(inRange.contains(p2));
    }

    @Test
    @DisplayName("Two-condition search excludes items matching only one condition")
    void twoConditionSearchRequiresBothConditions() {
        // p1 is APARTMENT with 15000.75 (fails maxRent <= 15000.50)
        // p3 is APARTMENT with 15000.25 (matches both)
        List<Property> matched = propertyRepo.findByTypeAndMaxRent(PropertyType.APARTMENT, 15000.50);

        assertEquals(List.of(p3), matched);
    }

    @Test
    @DisplayName("Text partial search and distinct mapping return expected results")
    void textSearchAndDistinctMapping() {
        List<Property> chernivtsi = propertyRepo.findByAddressContaining("Чернівці");
        List<String> distinctTenants = contractRepo.findDistinctTenantNamesByStatus(ContractStatus.ACTIVE);

        assertEquals(2, chernivtsi.size());
        assertEquals(List.of("Андрій Бойко", "Олена Коваль"), distinctTenants);
    }

    @Test
    @DisplayName("Single-object search returns Optional.empty when no match exists")
    void singleObjectSearchReturnsEmptyOptionalWhenNotFound() {
        Optional<Property> missing = propertyRepo.findFirstByAddressContaining("Неіснуюча вулиця");

        assertTrue(missing.isEmpty());
    }

    @Test
    @DisplayName("groupingBy produces expected number of groups and group sizes")
    void groupingByProducesExpectedGroups() {
        Map<PropertyType, List<Property>> grouped = propertyRepo.groupByType();
        Map<ContractStatus, Long> counts = contractRepo.countByStatus();

        assertEquals(2, grouped.size());
        assertEquals(2, grouped.get(PropertyType.APARTMENT).size());
        assertEquals(1, grouped.get(PropertyType.COMMERCIAL).size());
        assertEquals(3L, counts.get(ContractStatus.ACTIVE));
    }

    @Test
    @DisplayName("Aggregation on an empty repository does not throw and returns zero")
    void aggregationOnEmptyRepositoryReturnsZero() {
        PropertyRepository emptyProperties = new PropertyRepository();
        LeaseContractRepository emptyContracts = new LeaseContractRepository();

        assertEquals(0.0, emptyProperties.calculateTotalMonthlyRent());
        assertEquals(0.0, emptyContracts.calculateTotalDeposit());
    }

    @Test
    @DisplayName("Reusing an already consumed stream throws IllegalStateException")
    void reusingConsumedStreamThrowsIllegalStateException() {
        Stream<Property> stream = propertyRepo.stream();
        assertEquals(3, stream.count());

        assertThrows(IllegalStateException.class, stream::count);
    }
}