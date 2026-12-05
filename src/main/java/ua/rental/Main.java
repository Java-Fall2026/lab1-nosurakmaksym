package ua.rental;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.rental.io.LandlordLoader;
import ua.rental.model.ContractStatus;
import ua.rental.model.Landlord;
import ua.rental.model.LeaseContract;
import ua.rental.model.Property;
import ua.rental.model.PropertyType;
import ua.rental.repository.LeaseContractRepository;
import ua.rental.repository.PropertyRepository;
import ua.rental.repository.SortOrder;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));

        System.out.println("1. Наповнення доменних репозиторіїв");
        LandlordLoader loader = new LandlordLoader();
        List<Landlord> landlords = loader.loadFromFile(Path.of("data", "landlords.csv"));
        Landlord owner1 = landlords.get(0);
        Landlord owner2 = landlords.get(1);

        PropertyRepository propertyRepo = new PropertyRepository();
        Property p1 = Property.of("CAD-73-301", "м. Чернівці, вул. Університетська, 15", owner1, PropertyType.APARTMENT, 14500.50);
        Property p2 = Property.of("CAD-73-101", "м. Чернівці, вул. Головна, 42", owner2, PropertyType.COMMERCIAL, 28000.00);
        Property p3 = Property.of("CAD-73-205", "м. Чернівці, вул. Садова, 8", owner1, PropertyType.APARTMENT, 14500.90);
        Property p4 = Property.of("CAD-73-410", "м. Коломия, вул. Театральна, 3", owner2, PropertyType.COMMERCIAL, 19500.00);
        propertyRepo.addAll(List.of(p1, p2, p3, p4));

        LeaseContractRepository contractRepo = new LeaseContractRepository();
        LeaseContract c1 = new LeaseContract(
                "CNT-2026-03", p1, "Тарас Бондаренко",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 9, 1),
                15000.00, ContractStatus.ACTIVE
        );
        LeaseContract c2 = new LeaseContract(
                "CNT-2026-01", p2, "Марія Мельник",
                LocalDate.of(2026, 1, 15), LocalDate.of(2026, 12, 15),
                30000.00, ContractStatus.ACTIVE
        );
        LeaseContract c3 = new LeaseContract(
                "CNT-2026-02", p3, "Тарас Бондаренко",
                LocalDate.of(2026, 2, 10), LocalDate.of(2026, 8, 10),
                16000.00, ContractStatus.ACTIVE
        );
        contractRepo.addAll(List.of(c1, c2, c3));

        System.out.println("\n2. Природний порядок та доменне сортування");
        List<Property> naturalSorted = new ArrayList<>(propertyRepo.findAll());
        Collections.sort(naturalSorted);
        System.out.println("Природний порядок Property (за кадастровим номером):");
        naturalSorted.forEach(p -> System.out.println("  " + p.getCadastralNumber() + " — " + p.getMonthlyRent()));

        System.out.println("Сортування Property за ціною (зростання):");
        propertyRepo.findAllSortedByRentAsc()
                .forEach(p -> System.out.println("  " + p.getCadastralNumber() + ": " + p.getMonthlyRent()));

        System.out.println("Багаторівневе сортування Property (тип ASC, ціна DESC):");
        propertyRepo.findAllSortedByTypeAndRentDesc()
                .forEach(p -> System.out.println("  " + p.getType() + " | " + p.getCadastralNumber() + ": " + p.getMonthlyRent()));

        System.out.println("Багаторівневе сортування LeaseContract (статус, дата початку, орендар):");
        contractRepo.findAllSortedByStatusAndStartDate()
                .forEach(c -> System.out.println("  " + c.getContractNumber() + " | " + c.getStartDate() + " | " + c.getTenantName()));

        System.out.println("\n3. Сортування за ключем (ASC та DESC) ===");
        System.out.println("ASC:  " + propertyRepo.findAllSortedByIdentity(SortOrder.ASC).stream().map(Property::getCadastralNumber).toList());
        System.out.println("DESC: " + propertyRepo.findAllSortedByIdentity(SortOrder.DESC).stream().map(Property::getCadastralNumber).toList());

        System.out.println("\n4. Поведінка TreeSet із власним компаратором ===");
        Set<Property> byTypeSet = new TreeSet<>(Comparator.comparing(Property::getType));
        byTypeSet.add(p1); 
        byTypeSet.add(p3);
        System.out.println("Додано 2 різні об'єкти APARTMENT, розмір TreeSet: " + byTypeSet.size());

        System.out.println("\n5. Пошук через Stream API");
        System.out.println("Адреса містить 'Чернівці': " + propertyRepo.findByAddressContaining("Чернівці").size() + " об'єкт(и)");
        System.out.println("Оренда в діапазоні [14000, 20000]: " + propertyRepo.findByRentRange(14000, 20000).size() + " об'єкт(и)");
        System.out.println("APARTMENT з ціною <= 14500.60: " + propertyRepo.findByTypeAndMaxRent(PropertyType.APARTMENT, 14500.60).size() + " об'єкт(и)");
        System.out.println("Топ-2 найдешевші об'єкти: " + propertyRepo.findTopCheapestProperties(2).stream().map(Property::getCadastralNumber).toList());
        System.out.println("Унікальні орендарі ACTIVE: " + contractRepo.findDistinctTenantNamesByStatus(ContractStatus.ACTIVE));
        System.out.println("Договори з датою початку у лютому-березні 2026: " +
                contractRepo.findByStartDateRange(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)).size());
        System.out.println("Договори ACTIVE із завдатком >= 20000: " +
                contractRepo.findByStatusAndMinDeposit(ContractStatus.ACTIVE, 20000).size());

        System.out.println("\n6. Робота з Optional для відсутнього результату");
        String foundAddress = propertyRepo.findFirstByAddressContaining("Садова")
                .map(Property::getAddress)
                .orElse("Не знайдено");
        System.out.println("Знайдена адреса через map().orElse(): " + foundAddress);

        String missingAddress = propertyRepo.findFirstByAddressContaining("Хрещатик")
                .map(Property::getAddress)
                .orElseGet(() -> "Адресу за запитом не знайдено");
        System.out.println("Відсутня адреса через map().orElseGet(): " + missingAddress);

        System.out.println("\n7. Групування та агрегація");
        System.out.println("Групування об'єктів за типом: " + propertyRepo.groupByType().keySet());
        System.out.println("Середня оренда за типом: " + propertyRepo.averageRentByType());
        System.out.println("Загальна місячна оренда (reduce): " + propertyRepo.calculateTotalMonthlyRent());
        System.out.println("Кількість договорів за статусом: " + contractRepo.countByStatus());
        System.out.println("Загальна сума завдатків (reduce): " + contractRepo.calculateTotalDeposit());

        System.out.println("\n8. Повторне використання вже спожитого Stream");
        Stream<Property> propertyStream = propertyRepo.stream();
        long count = propertyStream.count();
        System.out.println("Перше споживання стріму (count): " + count);
        try {
            long secondCount = propertyStream.count();
            System.out.println("Друге споживання: " + secondCount);
        } catch (IllegalStateException e) {
            log.error("Attempted to reuse an already consumed Stream<Property>: {}", e.getMessage());
            System.out.println("Перехоплено виняток повторного використання стріму: " + e.getMessage());
        }
    }
}