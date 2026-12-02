package com.studio.api.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studio.api.domain.*;
import com.studio.api.dto.OrderData.*;
import com.studio.api.error.ApiError;
import jakarta.validation.Validator;
import org.apache.commons.csv.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.security.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class CsvService {
    private static final String[] HEADER = {"code","title","description","clientId","status","type",
            "priority","recordingDate","hours","depositPaid","tags"};
    private static final int MAX_BYTES = 1_048_576;
    private static final int MAX_ROWS = 1000;

    public record RowError(long row, String message) {}
    public record Preview(UUID previewId, int valid, int invalid, List<RowError> errors) {}
    public record Applied(int created, int updated, int skipped, List<RowError> errors) {}

    private final OrderService orders;
    private final Validator validator;
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public CsvService(OrderService orders, Validator validator, JdbcTemplate db, ObjectMapper json) {
        this.orders = orders;
        this.validator = validator;
        this.db = db;
        this.json = json;
    }

    @Transactional(isolation=Isolation.REPEATABLE_READ)
    public Preview preview(UUID user, MultipartFile file, ImportMode mode) throws IOException {
        byte[] bytes = read(file);
        Map<Long, Long> versions = new LinkedHashMap<>();
        List<RowError> errors = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (CSVRecord row : parse(bytes)) {
            long line = row.getRecordNumber() + 1;
            try {
                Input input = input(row);
                if (!codes.add(input.code())) throw ApiError.bad("Код уже встречался в файле");
                Long version = orders.checkImport(input, mode);
                versions.put(line, version == null ? -1L : version);
            } catch (ApiError ex) {
                errors.add(new RowError(line, ex.getMessage()));
            }
        }
        UUID id = UUID.randomUUID();
        db.update("DELETE FROM csv_preview WHERE expires_at <= now()");
        db.update("INSERT INTO csv_preview(id,user_id,digest,versions) VALUES (?,?,?,?)",
                id, user, digest(bytes), json.writeValueAsString(versions));
        return new Preview(id, versions.size(), errors.size(), errors);
    }

    public Applied apply(UUID user, MultipartFile file, UUID preview) throws IOException {
        byte[] bytes = read(file);
        List<CSVRecord> rows = parse(bytes);
        String content = db.query("""
                DELETE FROM csv_preview WHERE id=? AND user_id=? AND digest=? AND expires_at > now() RETURNING versions
                """, (rs,row) -> rs.getString(1), preview, user, digest(bytes))
                .stream().findFirst().orElseThrow(() -> ApiError.conflict("Проверка устарела, уже применена или файл изменился"));
        Map<Long, Long> versions = json.readValue(content, new TypeReference<>() {});
        int created = 0;
        int updated = 0;
        List<RowError> failures = new ArrayList<>();
        for (CSVRecord row : rows) {
            long line = row.getRecordNumber() + 1;
            Long version = versions.get(line);
            if (version == null) continue;
            try {
                if (orders.importRow(input(row), version == -1 ? null : version)) created++;
                else updated++;
            } catch (ApiError ex) {
                failures.add(new RowError(line, ex.getMessage()));
            } catch (OptimisticLockingFailureException | DataIntegrityViolationException ex) {
                failures.add(new RowError(line, "Конфликт данных. Повторите проверку CSV"));
            }
        }
        return new Applied(created, updated, rows.size() - versions.size(), failures);
    }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public void export(Filter filter, String sort, String direction, Writer writer) throws IOException {
        var page = orders.exportPage(filter, 0, sort, direction);
        var csv = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(HEADER).get());
        while (true) {
            for (Details order : page) {
                csv.printRecord(order.code(), spreadsheetSafe(order.title()), spreadsheetSafe(order.description()),
                        order.clientId(), order.status().name(), order.type().name(), order.priority().name(),
                        order.recordingDate(), order.hours(), order.depositPaid(), spreadsheetSafe(String.join("|", order.tags())));
            }
            if (!page.hasNext()) break;
            page = orders.exportPage(filter, page.getNumber() + 1, sort, direction);
        }
        csv.flush();
    }

    private Input input(CSVRecord row) {
        if (!row.isConsistent()) throw ApiError.bad("Число столбцов не совпадает с заголовком");
        try {
            String deposit = row.get("depositPaid");
            if (!deposit.equalsIgnoreCase("true") && !deposit.equalsIgnoreCase("false"))
                throw ApiError.bad("depositPaid должен содержать true или false");
            String tags = decodeText(row.get("tags"));
            Input input = new Input(row.get("code"), decodeText(row.get("title")), decodeText(row.get("description")),
                    UUID.fromString(row.get("clientId")), OrderStatus.valueOf(row.get("status")),
                    RecordingType.valueOf(row.get("type")), Priority.valueOf(row.get("priority")),
                    LocalDate.parse(row.get("recordingDate")), Integer.parseInt(row.get("hours")),
                    Boolean.valueOf(deposit), tags.isEmpty() ? Set.of() : new LinkedHashSet<>(Arrays.asList(tags.split("\\|", -1))), null);
            var errors = validator.validate(input);
            if (!errors.isEmpty()) {
                var error = errors.stream().min(Comparator.comparing(e -> e.getPropertyPath().toString())).orElseThrow();
                throw ApiError.bad(error.getPropertyPath() + ": " + error.getMessage());
            }
            return input;
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            throw ApiError.bad("Проверьте UUID клиента, перечисления, дату и число часов");
        }
    }

    private static List<CSVRecord> parse(byte[] bytes) {
        try {
            String input = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (input.startsWith("\uFEFF")) input = input.substring(1);
            try (var parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(new StringReader(input))) {
                if (!parser.getHeaderNames().equals(List.of(HEADER))) throw ApiError.bad("Заголовок CSV должен совпадать с форматом экспорта");
                List<CSVRecord> records = parser.stream().limit(MAX_ROWS + 1L).toList();
                if (records.isEmpty() || records.size() > MAX_ROWS) throw ApiError.bad("CSV должен содержать от 1 до 1000 строк данных");
                return records;
            }
        } catch (IOException | UncheckedIOException | IllegalArgumentException ex) {
            throw ApiError.bad("Файл должен быть корректным CSV в UTF-8");
        }
    }

    private static byte[] read(MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) throw ApiError.bad("Выберите непустой CSV-файл до 1 МБ");
        return file.getBytes();
    }

    private static String spreadsheetSafe(String value) {
        return value.startsWith("'") || formulaLike(value) ? "'" + value : value;
    }

    private static String decodeText(String value) {
        if (value.startsWith("'") && (value.startsWith("''") || formulaLike(value.substring(1)))) return value.substring(1);
        return value;
    }

    private static boolean formulaLike(String value) {
        String stripped = value.stripLeading();
        return value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")
                || (!stripped.isEmpty() && "=+-@＝＋－＠".indexOf(stripped.charAt(0)) >= 0);
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
