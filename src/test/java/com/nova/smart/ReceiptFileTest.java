package com.nova.smart;

import static com.nova.smart.util.Rules.decimal;

import static org.junit.jupiter.api.Assertions.*;

import com.nova.smart.config.Database;
import com.nova.smart.model.Session;
import com.nova.smart.service.AuthService;
import com.nova.smart.service.InventoryService;
import com.nova.smart.service.ReceiptFile;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Nhập phiếu từ file Excel giao hàng của cửa hàng. */
class ReceiptFileTest {
    private static final String HEADER = "Mã lô|Mã SP|Tên hàng|ĐVT|Số lượng|Đơn giá|NSX|HSD";
    @TempDir Path folder;
    private InventoryService inventory;
    private Session im;
    private Session sp;

    @BeforeEach
    void setup() {
        Database db =
                new Database(
                        "jdbc:h2:mem:x"
                                + UUID.randomUUID()
                                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        db.initialize();
        inventory = new InventoryService(db);
        im = new AuthService(db).login("inventory", "Nova@12345");
        sp = new AuthService(db).login("sales", "Nova@12345");
    }

    /** Mỗi chuỗi là một dòng Excel, các ô cách nhau bằng |; "#5" là ô số, còn lại là ô chữ. */
    private Path excel(String extra, String... rows) throws Exception {
        StringBuilder sheet = new StringBuilder("<worksheet><sheetData>");
        for (int r = 0; r < rows.length; r++) {
            sheet.append("<row r=\"").append(r + 1).append("\">");
            String[] cells = rows[r].split("\\|", -1);
            for (int c = 0; c < cells.length; c++) {
                String place = " r=\"" + (char) ('A' + c) + (r + 1) + "\"";
                if (cells[c].startsWith("#")) {
                    sheet.append("<c" + place + "><v>" + cells[c].substring(1) + "</v></c>");
                } else if (!cells[c].isEmpty()) {
                    sheet.append(
                            "<c" + place + " t=\"inlineStr\"><is><t>" + cells[c] + "</t></is></c>");
                }
            }
            sheet.append("</row>");
        }
        sheet.append("</sheetData>").append(extra).append("</worksheet>");
        Path file = folder.resolve(UUID.randomUUID() + ".xlsx");
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            part(
                    zip,
                    "xl/workbook.xml",
                    "<workbook xmlns:r=\"urn:r\"><sheets><sheet name=\"A\" r:id=\"r1\"/></sheets></workbook>");
            part(
                    zip,
                    "xl/_rels/workbook.xml.rels",
                    "<Relationships><Relationship Id=\"r1\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
            part(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        }
        return file;
    }

    private static void part(ZipOutputStream zip, String name, String content) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
    }

    private ReceiptFile read(String... rows) throws Exception {
        return inventory.readReceiptFile(im, excel("", rows));
    }

    private String refused(String... rows) {
        return assertThrows(IllegalArgumentException.class, () -> read(rows)).getMessage();
    }

    @Test
    void sampleFileFillsReceiptAndOnlyGoodUnitsEnterStock() {
        Path sample = Path.of("mau-excel/lo-hang-giao-mau.xlsx");
        int receipts = inventory.receipts(im).size();
        var file = inventory.readReceiptFile(im, sample);
        assertEquals(receipts, inventory.receipts(im).size(), "Đọc file chưa ghi CSDL");
        assertEquals(2L, file.supplierId());
        assertEquals(LocalDate.of(2027, 1, 1), file.date());
        assertEquals(6, file.lines().size());
        var first = file.lines().getFirst();
        assertEquals("LH2701-01", first.lot());
        assertEquals(new BigDecimal("120"), first.delivered());
        assertEquals(new BigDecimal("24500"), first.cost());
        assertEquals(LocalDate.of(2026, 12, 20), first.manufactured());
        assertEquals(LocalDate.of(2027, 6, 20), first.expires());
        assertEquals(new BigDecimal("50.5"), file.lines().get(1).delivered());

        var lines = new java.util.ArrayList<>(file.lines());
        lines.set(
                0,
                new InventoryService.ReceiptLine(
                        first.productId(),
                        first.planned(),
                        first.delivered(),
                        new BigDecimal("5"),
                        first.cost(),
                        first.lot(),
                        LocalDate.now(),
                        LocalDate.now().plusDays(30)));
        long id = inventory.saveReceipt(im, null, file.supplierId(), file.date(), lines.subList(0, 1));
        inventory.confirmReceipt(im, id);
        var batch =
                inventory.inventory(im).stream()
                        .filter(b -> "LH2701-01".equals(b.get("supplier_lot")))
                        .findFirst()
                        .orElseThrow();
        assertEquals(0, decimal(batch.get("stock")).compareTo(new BigDecimal("115")));
        assertTrue(
                inventory.readReceiptFile(im, sample).notes().getFirst().contains("coi chừng nhập trùng"));
    }

    @Test
    void readsTextDatesMoneyFooterAndMergedLot() throws Exception {
        var file =
                inventory.readReceiptFile(
                        im,
                        excel(
                                "<mergeCells><mergeCell ref=\"A4:A5\"/></mergeCells>",
                                "Nhà cung cấp: nông sản mekong",
                                "Ngày nhập|31/12/2026",
                                HEADER,
                                "L1|sp001||hộp|12|24.500đ|1/12/2026|2030-01-31",
                                "||Gạo thơm ST25|KG|#12.300000000000001||#46357|",
                                "Tổng cộng||||#24.3",
                                "",
                                "Người giao"));
        assertEquals(1L, file.supplierId());
        assertEquals(LocalDate.of(2026, 12, 31), file.date());
        assertEquals(2, file.lines().size());
        assertEquals(new BigDecimal("24500"), file.lines().getFirst().cost());
        assertEquals(LocalDate.of(2030, 1, 31), file.lines().getFirst().expires());
        var second = file.lines().get(1);
        assertEquals("L1", second.lot());
        assertEquals(new BigDecimal("12.3"), second.delivered());
        assertEquals(LocalDate.of(2026, 12, 1), second.manufactured());
        assertTrue(file.notes().getFirst().contains("chưa có đơn giá"));
    }

    @Test
    void reportsEveryBadRowAndAcceptsNone() {
        String message =
                refused(
                        HEADER,
                        "L1|SP001||Hộp|#5||31/02/2027|",
                        "L2|SP999||Hộp|#5",
                        "|SP001||Hộp|#5",
                        "L4|SP001||Thùng|#5",
                        "L5|SP001||Hộp|#1.5",
                        "L6|SP002||KG|1.250",
                        "L7|SP001||Hộp|",
                        "L8|SP001||Hộp|#3");
        for (String part :
                new String[] {
                    "có 7 chỗ", "Dòng 2: Ngày sản xuất", "Dòng 3: Không có sản phẩm \"SP999\"",
                    "Dòng 4: Thiếu mã lô", "Dòng 5: Đơn vị \"Thùng\"", "Dòng 6: Đơn vị đếm",
                    "Dòng 7: Số lượng giao \"1.250\"", "Dòng 8: Thiếu số lượng giao"
                }) {
            assertTrue(message.contains(part), part + " / " + message);
        }
    }

    @Test
    void refusesWrongFilesAndOtherRoles() throws Exception {
        assertTrue(refused("Mã SP|Số lượng", "SP001|#5").contains("thiếu cột Mã lô"));
        assertTrue(refused("Chào bạn").contains("Không thấy bảng hàng"));
        assertTrue(refused(HEADER).contains("chưa có dòng hàng"));
        Path fake = Files.writeString(folder.resolve("a.xlsx"), "không phải excel");
        Path old = Files.writeString(folder.resolve("a.xls"), "x");
        for (Path file : new Path[] {fake, old}) {
            assertThrows(
                    IllegalArgumentException.class, () -> inventory.readReceiptFile(im, file));
        }
        Path good = excel("", HEADER, "L1|SP001|||#5");
        assertThrows(IllegalArgumentException.class, () -> inventory.readReceiptFile(sp, good));
    }
}
