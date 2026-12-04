package ua.rental.repository;

import ua.rental.model.Landlord;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class SearchBenchmark {

    static {
        if (System.getProperty("logback.configurationFile") == null) {
            System.setProperty("logback.configurationFile", "logback-benchmark.xml");
        }
    }

    private static final int ENTITY_COUNT = 100_000;
    private static final int WARMUP_ITERATIONS = 5_000;
    private static final int MEASURED_TRIALS = 15;
    private static final int OPS_PER_TRIAL = 1_000;

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));

        IdentityExtractor<Landlord> extractor = Landlord::taxCode;
        GenericRepository<Landlord> repository = new GenericRepository<>(Landlord.class, extractor);

        for (int i = 0; i < ENTITY_COUNT; i++) {
            String taxCode = String.format("TAX%06d", i);
            repository.add(new Landlord(taxCode, "Landlord User", "+380501234567"));
        }

        List<Landlord> snapshotList = repository.findAll();

        String firstId = "TAX000000";
        String lastId = String.format("TAX%06d", ENTITY_COUNT - 1);
        String missingId = "TAX999999";

        int warmupHits = 0;
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            if (repository.findByIdentity(firstId).isPresent()) warmupHits++;
            if (repository.findByIdentity(lastId).isPresent()) warmupHits++;
            if (repository.findByIdentity(missingId).isPresent()) warmupHits++;
            if (linearSearch(snapshotList, firstId, extractor).isPresent()) warmupHits++;
            if (linearSearch(snapshotList, lastId, extractor).isPresent()) warmupHits++;
            if (linearSearch(snapshotList, missingId, extractor).isPresent()) warmupHits++;
        }
        if (warmupHits < 0) {
            System.out.println(warmupHits);
        }

        long mapFirstNs = measureMedianMapLookup(repository, firstId);
        long listFirstNs = measureMedianLinearLookup(snapshotList, firstId, extractor);

        long mapLastNs = measureMedianMapLookup(repository, lastId);
        long listLastNs = measureMedianLinearLookup(snapshotList, lastId, extractor);

        long mapMissingNs = measureMedianMapLookup(repository, missingId);
        long listMissingNs = measureMedianLinearLookup(snapshotList, missingId, extractor);

        System.out.println("=== Результати бенчмарку (100 000 елементів, медіана в наносекундах) ===");
        System.out.println("| Сценарій пошуку | Map (`GenericRepository`), нс | List (`linearSearch`), нс | Прискорення (разів) |");
        System.out.println("| :--- | :---: | :---: | :---: |");
        printRow("Перший елемент (`TAX000000`)", mapFirstNs, listFirstNs);
        printRow("Останній елемент (`TAX099999`)", mapLastNs, listLastNs);
        printRow("Відсутній елемент (`TAX999999`)", mapMissingNs, listMissingNs);
    }

    private static <E> Optional<E> linearSearch(
            List<E> items, String identity, IdentityExtractor<E> extractor) {
        for (E item : items) {
            if (identity.equals(extractor.identityOf(item))) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    private static long measureMedianMapLookup(GenericRepository<Landlord> repo, String targetId) {
        long[] samples = new long[MEASURED_TRIALS];
        int hits = 0;
        for (int t = 0; t < MEASURED_TRIALS; t++) {
            long start = System.nanoTime();
            for (int i = 0; i < OPS_PER_TRIAL; i++) {
                if (repo.findByIdentity(targetId).isPresent()) {
                    hits++;
                }
            }
            long elapsed = System.nanoTime() - start;
            samples[t] = elapsed / OPS_PER_TRIAL;
        }
        if (hits < 0) {
            System.out.println(hits);
        }
        Arrays.sort(samples);
        return samples[MEASURED_TRIALS / 2];
    }

    private static long measureMedianLinearLookup(
            List<Landlord> list, String targetId, IdentityExtractor<Landlord> extractor) {
        long[] samples = new long[MEASURED_TRIALS];
        int hits = 0;
        for (int t = 0; t < MEASURED_TRIALS; t++) {
            long start = System.nanoTime();
            for (int i = 0; i < OPS_PER_TRIAL; i++) {
                if (linearSearch(list, targetId, extractor).isPresent()) {
                    hits++;
                }
            }
            long elapsed = System.nanoTime() - start;
            samples[t] = elapsed / OPS_PER_TRIAL;
        }
        if (hits < 0) {
            System.out.println(hits);
        }
        Arrays.sort(samples);
        return samples[MEASURED_TRIALS / 2];
    }

    private static void printRow(String scenario, long mapNs, long listNs) {
        double speedup = mapNs > 0 ? (double) listNs / mapNs : 0.0;
        System.out.printf("| %s | %d | %d | %.1fx |%n", scenario, mapNs, listNs, speedup);
    }
}