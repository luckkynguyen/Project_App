package com.nova.smart.service;

import static com.nova.smart.util.Rules.check;
import static com.nova.smart.util.Rules.id;
import static com.nova.smart.util.Rules.text;

import com.nova.smart.dao.Sql;
import com.nova.smart.dao.StoreDao;
import com.nova.smart.util.ExcelReader;
import com.nova.smart.util.ExcelReader.Cell;
import com.nova.smart.util.ExcelReader.Sheet;
import com.nova.smart.util.Rules;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nội dung file Excel giao hàng của cửa hàng, đã đối chiếu với sản phẩm và nhà cung cấp trong CSDL.
 * File có lỗi thì báo đủ các dòng lỗi và không nhận dòng nào. Đọc file không ghi gì vào CSDL.
 *
 * @param supplierId nhà cung cấp, null khi file không ghi
 * @param date ngày giao, null khi file không ghi
 * @param notes những điều nhân viên nên xem lại trước khi lưu
 */
public record ReceiptFile(
        Long supplierId,
        LocalDate date,
        List<InventoryService.ReceiptLine> lines,
        List<String> notes) {
    private static final int HEADER_SEARCH = 40;
    private static final int SHOWN_ERRORS = 8;
    private static final BigDecimal FIRST_DAY = new BigDecimal("20000");
    private static final BigDecimal LAST_DAY = new BigDecimal("80000");

    /** Các cột nhận được và những tên cột thường gặp, viết thường không dấu. */
    private enum Column {
        LOT("ma lo", "ten ma lo", "ten lo", "so lo", "lo", "ma lo hang", "lo hang",
                "lo nha cung cap", "lot", "lot number", "supplier lot", "batch", "batch code"),
        CODE("ma san pham", "ma sp", "ma hang", "ma hang hoa", "product code", "sku"),
        BARCODE("ma vach", "barcode"),
        NAME("ten san pham", "san pham", "ten sp", "ten hang", "ten hang hoa", "hang hoa",
                "product", "product name"),
        UNIT("don vi", "don vi tinh", "dvt", "unit"),
        DELIVERED("so luong", "sl", "so luong giao", "sl giao", "so giao", "so thuc giao",
                "da giao", "quantity", "delivered", "delivered quantity"),
        DAMAGED("so hong", "hong", "hu hong", "so luong hong", "sl hong", "so luong hu hong",
                "damaged", "damaged quantity"),
        COST("don gia nhap", "don gia", "gia nhap", "unit cost", "cost"),
        MADE("ngay san xuat", "ngay sx", "nsx", "production date", "made on"),
        EXPIRY("han dung", "han su dung", "hsd", "ngay het han", "expiry", "expiry date"),
        SUPPLIER("nha cung cap", "ma nha cung cap", "ten nha cung cap", "ncc", "ma ncc",
                "supplier", "supplier code"),
        DATE("ngay giao", "ngay giao hang", "ngay nhap", "ngay nhap hang", "receipt date",
                "delivery date");

        private final Set<String> names;

        Column(String... names) {
            this.names = Set.of(names);
        }

        static Column of(String title) {
            String key = plain(title);
            for (Column column : values()) {
                if (column.names.contains(key)) {
                    return column;
                }
            }
            return null;
        }
    }

    static ReceiptFile read(StoreDao dao, Path path) {
        boolean missingColumns = false;
        for (Sheet sheet : ExcelReader.read(path)) {
            for (int row : sheet.rows().keySet()) {
                if (row > HEADER_SEARCH) {
                    break;
                }
                Map<Column, Integer> columns = new EnumMap<>(Column.class);
                sheet.rows()
                        .get(row)
                        .forEach(
                                (number, cell) -> {
                                    Column column = Column.of(cell.text());
                                    if (column != null) {
                                        columns.putIfAbsent(column, number);
                                    }
                                });
                boolean product =
                        columns.containsKey(Column.CODE)
                                || columns.containsKey(Column.BARCODE)
                                || columns.containsKey(Column.NAME);
                if (product && columns.containsKey(Column.DELIVERED)) {
                    if (columns.containsKey(Column.LOT)) {
                        return new Reading(dao, sheet, row, columns).result();
                    }
                    missingColumns = true;
                }
            }
        }
        check(!missingColumns, "File Excel thiếu cột Mã lô.");
        throw new IllegalArgumentException(
                "Không thấy bảng hàng trong file Excel. Cần một dòng tiêu đề có cột Mã lô, Mã sản"
                        + " phẩm (hoặc Tên sản phẩm) và Số lượng giao.");
    }

    /** Một lượt đọc bảng hàng, gom lỗi của mọi dòng để báo một lần. */
    private static final class Reading {
        private final StoreDao dao;
        private final Sheet sheet;
        private final int header;
        private final Map<Column, Integer> columns;
        private final List<Map<String, Object>> products;
        private final List<Map<String, Object>> suppliers;
        private final List<String> errors = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();
        private final Set<String> seen = new HashSet<>();
        private Long supplierId;
        private LocalDate date;

        Reading(StoreDao dao, Sheet sheet, int header, Map<Column, Integer> columns) {
            this.dao = dao;
            this.sheet = sheet;
            this.header = header;
            this.columns = columns;
            products = dao.list(Sql.SELECT_PRODUCTS_FOR_FILE);
            suppliers = dao.list(Sql.SELECT_SUPPLIERS_FOR_FILE);
        }

        ReceiptFile result() {
            sheet.rows().headMap(header).forEach((row, cells) -> heading(row, cells));
            List<InventoryService.ReceiptLine> lines = new ArrayList<>();
            int unpriced = 0;
            for (int row : sheet.rows().tailMap(header, false).keySet()) {
                if (isNotGoods(row)) {
                    continue;
                }
                try {
                    var line = line(row);
                    lines.add(line);
                    if (line.cost().signum() == 0) {
                        unpriced++;
                    }
                } catch (IllegalArgumentException invalid) {
                    errors.add("Dòng " + row + ": " + invalid.getMessage());
                }
            }
            check(!lines.isEmpty() || !errors.isEmpty(), "File Excel chưa có dòng hàng nào.");
            check(errors.isEmpty(), report());
            if (unpriced > 0) {
                notes.add("Có " + unpriced + " dòng chưa có đơn giá nhập, đang để 0 đồng.");
            }
            return new ReceiptFile(supplierId, date, lines, notes);
        }

        private String report() {
            List<String> shown = new ArrayList<>();
            shown.add("File Excel có " + errors.size() + " chỗ cần sửa, chưa nhận dòng nào:");
            shown.addAll(errors.subList(0, Math.min(SHOWN_ERRORS, errors.size())));
            if (errors.size() > SHOWN_ERRORS) {
                shown.add("và " + (errors.size() - SHOWN_ERRORS) + " chỗ khác.");
            }
            return String.join("\n", shown);
        }

        /** Phần trên bảng hàng: "Nhà cung cấp | NCC001" hoặc "Nhà cung cấp: NCC001" trong một ô. */
        private void heading(int row, java.util.TreeMap<Integer, Cell> cells) {
            for (var entry : cells.entrySet()) {
                String[] parts = entry.getValue().text().split(":", 2);
                Column column = Column.of(parts[0]);
                if (column != Column.SUPPLIER && column != Column.DATE) {
                    continue;
                }
                Cell value =
                        parts.length == 2 && !parts[1].isBlank()
                                ? new Cell(parts[1].strip(), false)
                                : cells.higherEntry(entry.getKey()) == null
                                        ? null
                                        : cells.higherEntry(entry.getKey()).getValue();
                try {
                    take(column, value);
                } catch (IllegalArgumentException invalid) {
                    errors.add("Dòng " + row + ": " + invalid.getMessage());
                }
            }
        }

        private void take(Column column, Cell value) {
            if (value == null) {
                return;
            }
            if (column == Column.DATE) {
                LocalDate found = day(value, "Ngày giao");
                check(date == null || date.equals(found), "Mỗi file chỉ được có một ngày giao.");
                date = found;
                return;
            }
            Map<String, Object> found = null;
            for (var supplier : suppliers) {
                if (same(supplier, "supplier_code", value) || same(supplier, "name", value)) {
                    found = supplier;
                }
            }
            check(found != null, "Không có nhà cung cấp \"" + value.text() + "\" trong app.");
            check(
                    "ACTIVE".equals(found.get("status")),
                    "Nhà cung cấp \"" + value.text() + "\" đã ngừng hoạt động.");
            long supplier = id(found, "supplier_id");
            check(
                    supplierId == null || supplierId == supplier,
                    "Mỗi file chỉ được có một nhà cung cấp.");
            supplierId = supplier;
        }

        /** Dòng tổng cộng hoặc chữ ký cuối bảng, không phải dòng hàng. */
        private boolean isNotGoods(int row) {
            if (get(row, Column.CODE) != null || get(row, Column.BARCODE) != null) {
                return false;
            }
            for (Cell cell : sheet.rows().get(row).values()) {
                if (Set.of("tong", "tong cong", "tong so", "cong", "total")
                        .contains(plain(cell.text()))) {
                    return true;
                }
            }
            long filled = columns.keySet().stream().filter(c -> get(row, c) != null).count();
            return get(row, Column.DELIVERED) == null && filled < 2;
        }

        private InventoryService.ReceiptLine line(int row) {
            Cell lotCell = shared(row, Column.LOT);
            check(lotCell != null, "Thiếu mã lô.");
            String lot = lotCell.text();
            check(lot.length() <= 50, "Mã lô dài quá 50 ký tự.");
            var product = product(row);
            unit(get(row, Column.UNIT), product);
            String type = text(product, "quantity_type");
            Cell deliveredCell = get(row, Column.DELIVERED);
            check(deliveredCell != null, "Thiếu số lượng giao.");
            BigDecimal delivered =
                    Rules.quantity(number(deliveredCell, "Số lượng giao"), type);
            Cell damagedCell = get(row, Column.DAMAGED);
            BigDecimal damaged =
                    damagedCell == null ? BigDecimal.ZERO : number(damagedCell, "Số hỏng");
            check(
                    damaged.signum() >= 0 && damaged.compareTo(delivered) <= 0,
                    "Số hỏng phải từ 0 đến số giao.");
            if (damaged.signum() > 0) {
                Rules.quantity(damaged, type);
            }
            BigDecimal cost = money(get(row, Column.COST));
            Cell madeCell = get(row, Column.MADE);
            Cell expiryCell = get(row, Column.EXPIRY);
            LocalDate made = madeCell == null ? null : day(madeCell, "Ngày sản xuất");
            LocalDate expiry = expiryCell == null ? null : day(expiryCell, "Hạn dùng");
            InventoryService.validateDates(made, expiry);
            take(Column.SUPPLIER, shared(row, Column.SUPPLIER));
            take(Column.DATE, shared(row, Column.DATE));
            review(row, lot, product, expiry);
            return new InventoryService.ReceiptLine(
                    id(product, "product_id"),
                    delivered,
                    delivered,
                    damaged,
                    cost,
                    lot,
                    made,
                    expiry);
        }

        /** Mã sản phẩm được ưu tiên, rồi tới mã vạch; file không có mã thì tìm đúng theo tên. */
        private Map<String, Object> product(int row) {
            Column by = null;
            for (Column column : List.of(Column.CODE, Column.BARCODE, Column.NAME)) {
                if (by == null && get(row, column) != null) {
                    by = column;
                }
            }
            check(by != null, "Thiếu mã hoặc tên sản phẩm.");
            Cell wanted = get(row, by);
            String key =
                    by == Column.CODE ? "product_code" : by == Column.BARCODE ? "barcode" : "name";
            List<Map<String, Object>> found =
                    products.stream().filter(p -> same(p, key, wanted)).toList();
            check(
                    !found.isEmpty(),
                    "Không có sản phẩm \"" + wanted.text() + "\" trong app.");
            check(
                    found.size() == 1,
                    "Có nhiều sản phẩm tên \"" + wanted.text() + "\", hãy ghi thêm mã sản phẩm.");
            var product = found.getFirst();
            check(
                    "ACTIVE".equals(product.get("status")),
                    "Sản phẩm \"" + wanted.text() + "\" đã ngừng hoạt động.");
            Cell name = get(row, Column.NAME);
            if (name != null && !same(product, "name", name)) {
                notes.add(
                        "Dòng "
                                + row
                                + ": file ghi \""
                                + name.text()
                                + "\" nhưng mã này trong app là \""
                                + text(product, "name")
                                + "\".");
            }
            return product;
        }

        /** Khác đơn vị (ví dụ thùng và hộp) thì số lượng sẽ sai nên không nhận. */
        private static void unit(Cell cell, Map<String, Object> product) {
            if (cell == null) {
                return;
            }
            String wanted = plain(cell.text());
            boolean matches =
                    wanted.equals(plain(text(product, "unit_code")))
                            || wanted.equals(plain(text(product, "unit")));
            for (String part : text(product, "unit").split("/")) {
                matches |= wanted.equals(plain(part));
            }
            check(
                    matches,
                    "Đơn vị \""
                            + cell.text()
                            + "\" khác đơn vị trong app là \""
                            + text(product, "unit")
                            + "\".");
        }

        private void review(int row, String lot, Map<String, Object> product, LocalDate expiry) {
            long productId = id(product, "product_id");
            if (!seen.add(lot.toLowerCase() + "\n" + productId)) {
                notes.add("Dòng " + row + ": lô " + lot + " bị ghi hai lần cho cùng sản phẩm.");
            }
            var earlier = dao.list(Sql.SELECT_RECEIPTS_WITH_LOT, lot, productId);
            if (!earlier.isEmpty()) {
                notes.add(
                        "Dòng "
                                + row
                                + ": lô "
                                + lot
                                + " đã có trong phiếu "
                                + text(earlier.getFirst(), "receipt_code")
                                + ", coi chừng nhập trùng.");
            }
            if (expiry != null && expiry.isBefore(LocalDate.now())) {
                notes.add("Dòng " + row + ": lô " + lot + " đã hết hạn dùng.");
            }
        }

        private Cell get(int row, Column column) {
            Integer number = columns.get(column);
            return number == null ? null : sheet.cell(row, number);
        }

        private Cell shared(int row, Column column) {
            Integer number = columns.get(column);
            return number == null ? null : sheet.mergedCell(row, number);
        }

        private LocalDate day(Cell cell, String title) {
            if (cell.number()) {
                BigDecimal serial = new BigDecimal(cell.text());
                if (serial.compareTo(FIRST_DAY) >= 0 && serial.compareTo(LAST_DAY) <= 0) {
                    return (sheet.from1904()
                                    ? LocalDate.of(1904, 1, 1)
                                    : LocalDate.of(1899, 12, 30))
                            .plusDays(serial.longValue());
                }
            } else {
                String value = cell.text().split("[ T]")[0];
                for (String pattern : List.of("d/M/uuuu", "d-M-uuuu", "d.M.uuuu", "uuuu-M-d")) {
                    try {
                        return LocalDate.parse(
                                value,
                                DateTimeFormatter.ofPattern(pattern)
                                        .withResolverStyle(ResolverStyle.STRICT));
                    } catch (DateTimeParseException other) {
                        // Thử kiểu ghi ngày tiếp theo.
                    }
                }
            }
            throw new IllegalArgumentException(
                    title + " \"" + cell.text() + "\" phải theo dạng ngày/tháng/năm.");
        }
    }

    /**
     * Ô chữ "1.250" có thể là một nghìn hai trăm năm mươi hoặc 1,25 nên không đoán, bắt ghi lại bằng
     * ô số.
     */
    private static BigDecimal number(Cell cell, String title) {
        String value = cell.text().replace(',', '.');
        check(
                cell.number()
                        || value.matches("-?\\d+(\\.\\d{1,2})?")
                        || value.matches("-?0\\.\\d{3}"),
                title + " \"" + cell.text() + "\" không phải là số.");
        return new BigDecimal(value);
    }

    /** Tiền VND không có số lẻ nên dấu chấm, dấu phẩy trong ô chữ là dấu ngăn cách hàng nghìn. */
    private static BigDecimal money(Cell cell) {
        if (cell == null) {
            return BigDecimal.ZERO;
        }
        String value = cell.text();
        if (!cell.number()) {
            value = value.replaceAll("(?i)\\s|vnd|vnđ|đ|₫", "");
            check(
                    value.matches("\\d+|\\d{1,3}([.,]\\d{3})+"),
                    "Đơn giá nhập \"" + cell.text() + "\" không phải là số.");
            value = value.replaceAll("[.,]", "");
        }
        BigDecimal cost = new BigDecimal(value);
        check(
                cost.signum() >= 0 && cost.stripTrailingZeros().scale() <= 0,
                "Giá nhập phải là VND nguyên không âm.");
        return cost;
    }

    private static boolean same(Map<String, Object> row, String key, Cell wanted) {
        return row.get(key) != null && squeeze(text(row, key)).equals(squeeze(wanted.text()));
    }

    /** Chữ hoa, chữ thường và khoảng trắng thừa không tính là khác; dấu tiếng Việt thì có. */
    private static String squeeze(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC)
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase();
    }

    /** "Đơn giá nhập (VND)" thành "don gia nhap". */
    private static String plain(String value) {
        return Normalizer.normalize(value.toLowerCase().replace('đ', 'd'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\([^)]*\\)", " ")
                .replaceAll("[^a-z0-9]+", " ")
                .strip();
    }
}
