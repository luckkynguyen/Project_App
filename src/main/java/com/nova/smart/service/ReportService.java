package com.nova.smart.service;

import static com.nova.smart.util.Rules.*;

import com.nova.smart.config.Database;
import com.nova.smart.dao.Sql;
import com.nova.smart.model.Session;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Management reports computed from confirmed transactions, with units kept separate. */
public final class ReportService {
    private final Database database;

    public ReportService(Database database) {
        this.database = database;
    }

    public record Filter(
            LocalDate from,
            LocalDate to,
            Long productId,
            Long supplierId,
            Long unitId,
            Long categoryId,
            int days,
            int top,
            Long batchId,
            String interval) {
        public Filter(
                LocalDate from,
                LocalDate to,
                Long productId,
                Long supplierId,
                Long unitId,
                Long categoryId,
                int days,
                int top) {
            this(from, to, productId, supplierId, unitId, categoryId, days, top, null, "DAY");
        }
    }

    public List<Map<String, Object>> report(Session session, String kind, Filter filter) {
        check(
                filter.from() != null
                        && filter.to() != null
                        && (kind.equals("expiry") || !filter.to().isBefore(filter.from())),
                "Khoảng ngày không hợp lệ.");
        check(filter.days() >= 0 && filter.top() > 0, "Số ngày phải không âm và top phải > 0.");
        return database.read(
                dao -> {
                    AuthService.require(
                            dao,
                            session,
                            kind.equals("price")
                                    ? "AD"
                                    : List.of("revenue", "best").contains(kind) ? "SM" : "IM");
                    LocalDateTime start = filter.from().atStartOfDay();
                    LocalDateTime end = filter.to().plusDays(1).atStartOfDay();
                    if (kind.equals("revenue")) {
                        return revenue(dao, filter, start, end);
                    }
                    if (kind.equals("stock")) {
                        return InventoryService.stockRows(dao).stream()
                                .filter(row -> matchesStock(row, filter))
                                .peek(
                                        row ->
                                                row.put(
                                                        "label",
                                                        row.get("batch_code")
                                                                + " · "
                                                                + row.get("name")
                                                                + " ("
                                                                + row.get("unit")
                                                                + ")"))
                                .toList();
                    }
                    if (kind.equals("price")) {
                        var products =
                                dao.list(
                                        Sql.PRICE_PRODUCTS, filter.productId(), filter.productId());
                        List<Map<String, Object>> result = new ArrayList<>();
                        for (var product : products) {
                            long productId = id(product, "product_id");
                            var records =
                                    new ArrayList<>(
                                            dao.list(Sql.SELECT_PRICE_HISTORY_1, productId, start));
                            if (!records.isEmpty()) {
                                records.getFirst()
                                        .put(
                                                "label",
                                                start.format(
                                                        java.time.format.DateTimeFormatter
                                                                .ofPattern(
                                                                        "yyyy-MM-dd"
                                                                            + " HH:mm:ss.SSS")));
                            }
                            records.addAll(
                                    dao.list(Sql.SELECT_PRICE_HISTORY_2, productId, start, end));
                            for (var row : records) {
                                row.putIfAbsent(
                                        "label",
                                        ((java.sql.Timestamp) row.get("effective_at"))
                                                .toLocalDateTime()
                                                .format(
                                                        java.time.format.DateTimeFormatter
                                                                .ofPattern(
                                                                        "yyyy-MM-dd"
                                                                            + " HH:mm:ss.SSS")));
                                row.put("product_code", product.get("product_code"));
                                row.put("name", product.get("name"));
                                row.put("value", row.get("new_price"));
                                result.add(row);
                            }
                        }
                        return result;
                    }
                    if (kind.equals("best")) {
                        check(
                                filter.unitId() != null,
                                "Chọn đơn vị để so sánh số lượng cùng đơn vị.");
                        var rows =
                                dao.list(
                                        Sql.SELECT_INVOICE_LINES_3,
                                        start,
                                        end,
                                        start,
                                        end,
                                        filter.unitId());
                        return rows.stream()
                                .filter(
                                        r ->
                                                filter.categoryId() == null
                                                        || id(r, "category_id")
                                                                == filter.categoryId())
                                .filter(
                                        r ->
                                                filter.productId() == null
                                                        || id(r, "product_id")
                                                                == filter.productId())
                                .sorted(
                                        (a, b) ->
                                                decimal(b.get("value"))
                                                        .compareTo(decimal(a.get("value"))))
                                .limit(filter.top())
                                .peek(
                                        r ->
                                                r.put(
                                                        "label",
                                                        r.get("name") + " (" + r.get("unit") + ")"))
                                .toList();
                    }
                    if (kind.equals("expiry")) {
                        var rows = InventoryService.stockRows(dao);
                        List<Map<String, Object>> result = new ArrayList<>();
                        for (var row : rows) {
                            LocalDate expiry = InventoryService.localDate(row.get("expires_on"));
                            if (decimal(row.get("stock")).signum() <= 0
                                    || expiry == null
                                    || expiry.isAfter(filter.from().plusDays(filter.days()))) {
                                continue;
                            }
                            if (!matchesStock(row, filter)) {
                                continue;
                            }
                            row.put(
                                    "condition",
                                    expiry.isBefore(filter.from()) ? "ĐÃ HẾT HẠN" : "SẮP HẾT HẠN");
                            row.put("label", row.get("batch_code") + " / " + row.get("unit"));
                            row.put("value", row.get("stock"));
                            result.add(row);
                        }
                        return result;
                    }
                    check(
                            List.of("damage", "received", "supplier").contains(kind),
                            "Báo cáo không hợp lệ.");
                    var rows = dao.list(Sql.SELECT_STOCK_RECEIPTS_4, filter.from(), filter.to());
                    Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
                    Map<String, java.util.Set<Long>> receipts = new LinkedHashMap<>();
                    for (var row : rows) {
                        if (filter.productId() != null
                                && id(row, "product_id") != filter.productId()) {
                            continue;
                        }
                        if (filter.supplierId() != null
                                && id(row, "supplier_id") != filter.supplierId()) {
                            continue;
                        }
                        if (filter.unitId() != null && id(row, "unit_id") != filter.unitId()) {
                            continue;
                        }
                        if (kind.equals("received")
                                && (decimal(row.get("accepted_qty")).signum() == 0
                                        || (filter.batchId() != null
                                                && id(row, "batch_id") != filter.batchId()))) {
                            continue;
                        }
                        String label =
                                switch (kind) {
                                    case "damage" -> row.get("supplier") + " / " + row.get("unit");
                                    case "received" ->
                                            row.get("batch_code")
                                                    + " / "
                                                    + row.get("product")
                                                    + " / "
                                                    + row.get("unit")
                                                    + " / "
                                                    + row.get("receipt_date");
                                    default ->
                                            row.get("supplier") + " / " + row.get("receipt_date");
                                };
                        String groupKey =
                                kind.equals("damage")
                                        ? row.get("supplier_id") + "/" + row.get("unit_id")
                                        : kind.equals("supplier")
                                                ? row.get("supplier_id")
                                                        + "/"
                                                        + row.get("receipt_date")
                                                : label;
                        var total =
                                grouped.computeIfAbsent(
                                        groupKey,
                                        key -> {
                                            var m = new LinkedHashMap<String, Object>();
                                            m.put("label", label);
                                            m.put("delivered", BigDecimal.ZERO);
                                            m.put("damaged", BigDecimal.ZERO);
                                            m.put("accepted", BigDecimal.ZERO);
                                            m.put("purchase_value", BigDecimal.ZERO);
                                            return m;
                                        });
                        if (kind.equals("supplier") && !total.containsKey("unit")) {
                            total.put("unit", row.get("unit"));
                        } else if (kind.equals("supplier")
                                && !row.get("unit").equals(total.get("unit"))) {
                            total.put("unit", "Nhiều đơn vị");
                        }
                        for (String[] pair :
                                new String[][] {
                                    {"delivered", "delivered_qty"},
                                    {"damaged", "damaged_qty"},
                                    {"accepted", "accepted_qty"}
                                }) {
                            total.put(
                                    pair[0],
                                    decimal(total.get(pair[0])).add(decimal(row.get(pair[1]))));
                        }
                        total.put(
                                "purchase_value",
                                decimal(total.get("purchase_value"))
                                        .add(
                                                money(
                                                        decimal(row.get("accepted_qty"))
                                                                .multiply(
                                                                        decimal(
                                                                                row.get(
                                                                                        "unit_cost"))))));
                        receipts.computeIfAbsent(groupKey, key -> new java.util.HashSet<>())
                                .add(id(row, "receipt_id"));
                    }
                    if (kind.equals("damage")) {
                        for (var supplier : dao.list(Sql.SELECT_SUPPLIERS_5)) {
                            if (filter.supplierId() != null
                                    && id(supplier, "supplier_id") != filter.supplierId()) {
                                continue;
                            }
                            boolean present =
                                    rows.stream()
                                            .anyMatch(
                                                    r ->
                                                            id(r, "supplier_id")
                                                                            == id(
                                                                                    supplier,
                                                                                    "supplier_id")
                                                                    && (filter.productId() == null
                                                                            || id(r, "product_id")
                                                                                    == filter
                                                                                            .productId())
                                                                    && (filter.unitId() == null
                                                                            || id(r, "unit_id")
                                                                                    == filter
                                                                                            .unitId()));
                            if (!present) {
                                String label = text(supplier, "name") + " / Chưa có hàng kiểm";
                                var empty = new LinkedHashMap<String, Object>();
                                empty.put("label", label);
                                empty.put("delivered", BigDecimal.ZERO);
                                empty.put("damaged", BigDecimal.ZERO);
                                empty.put("accepted", BigDecimal.ZERO);
                                empty.put("purchase_value", BigDecimal.ZERO);
                                grouped.put(label, empty);
                                receipts.put(label, java.util.Set.of());
                            }
                        }
                    }
                    for (var entry : grouped.entrySet()) {
                        var row = entry.getValue();
                        BigDecimal delivered = decimal(row.get("delivered"));
                        if (kind.equals("damage")) {
                            BigDecimal rate =
                                    delivered.signum() == 0
                                            ? BigDecimal.ZERO
                                            : decimal(row.get("damaged"))
                                                    .multiply(new BigDecimal("100"))
                                                    .divide(delivered, 2, RoundingMode.HALF_UP);
                            row.put("value", rate);
                            row.put(
                                    "assessment",
                                    delivered.signum() == 0
                                            ? "Chưa đánh giá"
                                            : decimal(row.get("damaged"))
                                                                    .multiply(new BigDecimal("100"))
                                                                    .compareTo(
                                                                            delivered.multiply(
                                                                                    new BigDecimal(
                                                                                            "5")))
                                                            <= 0
                                                    ? "ĐẠT ≤ 5%"
                                                    : "KHÔNG ĐẠT > 5%");
                        } else {
                            row.put(
                                    "value",
                                    row.get(
                                            kind.equals("received")
                                                    ? "accepted"
                                                    : "purchase_value"));
                        }
                        if ("Nhiều đơn vị".equals(row.get("unit"))) {
                            row.remove("accepted");
                            row.remove("delivered");
                            row.remove("damaged");
                        }
                        row.put("receipt_count", receipts.get(entry.getKey()).size());
                    }
                    return new ArrayList<>(grouped.values());
                });
    }

    private boolean matchesStock(Map<String, Object> row, Filter f) {
        return (f.productId() == null || id(row, "product_id") == f.productId())
                && (f.categoryId() == null || id(row, "category_id") == f.categoryId())
                && (f.unitId() == null || id(row, "unit_id") == f.unitId())
                && (f.batchId() == null || id(row, "batch_id") == f.batchId());
    }

    private List<Map<String, Object>> revenue(
            com.nova.smart.dao.StoreDao dao, Filter f, LocalDateTime start, LocalDateTime end) {
        check(List.of("DAY", "WEEK", "MONTH").contains(f.interval()), "Kỳ báo cáo không hợp lệ.");
        var periods = new java.util.TreeMap<LocalDate, Map<String, Object>>();
        for (var row :
                dao.list(
                        Sql.DAILY_REVENUE,
                        start,
                        end,
                        start,
                        end,
                        f.productId(),
                        f.productId(),
                        f.categoryId(),
                        f.categoryId())) {
            LocalDate day = InventoryService.localDate(row.get("report_date"));
            LocalDate period =
                    switch (f.interval()) {
                        case "WEEK" -> day.minusDays(day.getDayOfWeek().getValue() - 1L);
                        case "MONTH" -> day.withDayOfMonth(1);
                        default -> day;
                    };
            var total =
                    periods.computeIfAbsent(
                            period,
                            key -> {
                                Map<String, Object> entry = new LinkedHashMap<>();
                                entry.put("label", key.toString());
                                entry.put("sales_amount", BigDecimal.ZERO);
                                entry.put("refund", BigDecimal.ZERO);
                                return entry;
                            });
            for (String field : List.of("sales_amount", "refund")) {
                total.put(field, decimal(total.get(field)).add(decimal(row.get(field))));
            }
            total.put(
                    "value",
                    decimal(total.get("sales_amount")).subtract(decimal(total.get("refund"))));
        }
        return new ArrayList<>(periods.values());
    }
}
