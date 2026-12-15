package com.studio.api.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studio.api.dto.Orders.*;
import com.studio.api.domain.RecordingOrder;
import static com.studio.api.domain.StudioTypes.*;
import com.studio.api.error.Problem;
import com.studio.api.filter.OrderFilter;
import com.studio.api.repository.OrderRepository;
import com.studio.api.security.Current;
import jakarta.validation.Validator;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CsvService {
    private static final String[] HEADER = {"code", "title", "description", "status", "type", "priority",
            "clientId", "recordingDate", "hours", "paid", "tags"};
    public record RowError(long row, String message) {
    }
    public record Preview(UUID previewId, int valid, int invalid, List<RowError> errors) {
    }
    private record Row(UUID id, Input input) {
    }
    private record Check(List<Row> rows, List<RowError> errors) {
        String versions() {
            StringJoiner versions = new StringJoiner(",");
            for (Row row : rows) {
                versions.add(row.id() == null ? "new" : row.id() + "/" + row.input().version());
            }
            return versions.toString();
        }
    }

    private final OrderService orders;
    private final OrderRules rules;
    private final OrderRepository repository;
    private final JdbcClient db;
    private final Validator validator;
    private final ObjectMapper json;
    public CsvService(OrderService orders, OrderRules rules, OrderRepository repository, JdbcClient db,
            Validator validator, ObjectMapper json) {
        this.orders = orders;
        this.rules = rules;
        this.repository = repository;
        this.db = db;
        this.validator = validator;
        this.json = json;
    }
    public String export(OrderFilter filter) throws IOException {
        StringWriter out = new StringWriter();
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT.builder().setHeader(HEADER).get())) {
            for (View o : orders.export(filter))
                csv.printRecord(o.code(), o.title(), o.description(), o.status(), o.type(), o.priority(),
                        o.clientId(), o.recordingDate(), o.hours(), o.paid(),
                        json.writeValueAsString(o.tags()));
        }
        return out.toString();
    }
    private Row read(CSVRecord r, Mode mode, Set<String> codes) throws IOException {
        if (!r.isConsistent())
            throw Problem.bad("Число столбцов отличается от заголовка");
        String code = r.get("code");
        if (!codes.add(code))
            throw Problem.bad("Повтор кода в файле");
        RecordingOrder existing = repository.findByCode(code).orElse(null);
        if (existing != null && mode == Mode.NEW)
            throw Problem.bad("Код уже существует");
        if (!Set.of("true", "false").contains(r.get("paid")))
            throw Problem.bad("paid принимает true или false");
        Set<String> tags = json.readValue(r.get("tags"), new TypeReference<Set<String>>() {
        });
        Input input = new Input(code, r.get("title"), r.get("description"), Status.valueOf(r.get("status")),
                Type.valueOf(r.get("type")), Priority.valueOf(r.get("priority")),
                Integer.parseInt(r.get("clientId")), LocalDate.parse(r.get("recordingDate")),
                Integer.parseInt(r.get("hours")), Boolean.parseBoolean(r.get("paid")), tags,
                existing == null ? null : existing.version);
        var failures = validator.validate(input);
        if (!failures.isEmpty())
            throw Problem.bad("Проверьте поле " + failures.iterator().next().getPropertyPath());
        rules.validate(existing, input);
        return new Row(existing == null ? null : existing.uuid, input);
    }
    private Check check(String content, Mode mode) {
        List<Row> rows = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        try (CSVParser csv = CSVParser.parse(content, format)) {
            if (!csv.getHeaderNames().equals(List.of(HEADER)))
                throw Problem.bad("Заголовки CSV должны совпадать с экспортом");
            for (CSVRecord r : csv) {
                try {
                    rows.add(read(r, mode, codes));
                } catch (Problem e) {
                    errors.add(new RowError(r.getRecordNumber() + 1, e.getMessage()));
                } catch (IOException | IllegalArgumentException | java.time.DateTimeException e) {
                    errors.add(new RowError(r.getRecordNumber() + 1,
                            "Проверьте дату, числа, теги и перечисления"));
                }
            }
        } catch (IOException | UncheckedIOException e) {
            throw Problem.bad("Повреждённый CSV");
        }
        if (rows.isEmpty() && errors.isEmpty())
            throw Problem.bad("Файл пуст");
        return new Check(rows, errors);
    }
    public Preview preview(String content, Mode mode) {
        var check = check(content, mode);
        UUID id = null;
        if (check.errors().isEmpty()) {
            id = UUID.randomUUID();
            db.sql("delete from import_previews where expires_at<=now()").update();
            db.sql("insert into import_previews(id,account_id,content,mode,versions,expires_at) values(?,?,?,?,?,now()+interval '15 minutes')")
                    .params(id, Current.user().id(), content, mode.name(), check.versions()).update();
        }
        return new Preview(id, check.rows().size(), check.errors().size(), check.errors());
    }
    public int apply(UUID previewId) {
        var saved = db.sql(
                "delete from import_previews where id=? and account_id=? and expires_at>now() returning content,mode,versions")
                .params(previewId, Current.user().id()).query().listOfRows().stream().findFirst()
                .orElseThrow(Problem::missing);
        var check = check((String) saved.get("content"), Mode.valueOf((String) saved.get("mode")));
        if (!check.errors().isEmpty() || !check.versions().equals(saved.get("versions")))
            throw Problem.conflict("Данные изменились. Проверьте файл повторно");
        for (Row row : check.rows())
            orders.save(row.id(), row.input());
        return check.rows().size();
    }
}
