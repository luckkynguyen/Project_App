package com.nova.smart.util;

import static com.nova.smart.util.Rules.check;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Đọc chữ và số trong file .xlsx. File .xlsx là file nén chứa các trang XML nên chỉ cần thư viện có
 * sẵn của Java. Công thức lấy kết quả Excel đã lưu.
 */
public final class ExcelReader {
    private static final long MAX_BYTES = 30_000_000;

    private ExcelReader() {}

    /** Nội dung một ô; number cho biết Excel lưu ô này là số (kể cả ngày) hay là chữ. */
    public record Cell(String text, boolean number) {}

    /** Ô gộp theo chiều dọc trong một cột, ví dụ một mã lô dùng chung cho nhiều dòng. */
    private record Merge(int column, int first, int last) {}

    /** Một trang tính. Dòng và cột đánh số từ 1 như trong Excel. */
    public static final class Sheet {
        private final TreeMap<Integer, TreeMap<Integer, Cell>> rows = new TreeMap<>();
        private final List<Merge> merges = new ArrayList<>();
        private final boolean from1904;

        private Sheet(boolean from1904) {
            this.from1904 = from1904;
        }

        public TreeMap<Integer, TreeMap<Integer, Cell>> rows() {
            return rows;
        }

        /** Số ngày Excel tính từ mốc 1900, hoặc 1904 với file tạo bởi Excel đời cũ trên Mac. */
        public boolean from1904() {
            return from1904;
        }

        public Cell cell(int row, int column) {
            var cells = rows.get(row);
            return cells == null ? null : cells.get(column);
        }

        /** Như cell, nhưng ô trống nằm trong vùng gộp dọc thì lấy giá trị của ô đầu vùng. */
        public Cell mergedCell(int row, int column) {
            Cell own = cell(row, column);
            if (own != null) {
                return own;
            }
            for (Merge merge : merges) {
                if (merge.column == column && row >= merge.first && row <= merge.last) {
                    return cell(merge.first, column);
                }
            }
            return null;
        }
    }

    public static List<Sheet> read(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        check(
                name.endsWith(".xlsx"),
                "Chỉ đọc được file Excel đuôi .xlsx. Mở file trong Excel rồi chọn Lưu thành .xlsx.");
        try {
            check(Files.size(file) <= MAX_BYTES, "File Excel quá lớn.");
            try (ZipFile zip = new ZipFile(file.toFile())) {
                return sheets(zip);
            }
        } catch (ZipException | XMLStreamException | NumberFormatException damaged) {
            throw new IllegalArgumentException(
                    "File Excel bị lỗi hoặc có đặt mật khẩu nên không đọc được.", damaged);
        } catch (IOException unreadable) {
            throw new IllegalArgumentException(
                    "Không mở được file Excel. Hãy đóng file trong Excel rồi thử lại.", unreadable);
        }
    }

    private static List<Sheet> sheets(ZipFile zip) throws IOException, XMLStreamException {
        check(
                zip.getEntry("xl/workbook.xml") != null,
                "File này không phải file Excel .xlsx.");
        Map<String, String> targets = new HashMap<>();
        XMLStreamReader xml = open(zip, "xl/_rels/workbook.xml.rels");
        while (xml.hasNext()) {
            if (xml.next() == XMLStreamConstants.START_ELEMENT
                    && xml.getLocalName().equals("Relationship")) {
                targets.put(
                        xml.getAttributeValue(null, "Id"), xml.getAttributeValue(null, "Target"));
            }
        }
        List<String> parts = new ArrayList<>();
        boolean from1904 = false;
        xml = open(zip, "xl/workbook.xml");
        while (xml.hasNext()) {
            if (xml.next() != XMLStreamConstants.START_ELEMENT) {
                continue;
            }
            if (xml.getLocalName().equals("workbookPr")) {
                String flag = xml.getAttributeValue(null, "date1904");
                from1904 = "1".equals(flag) || "true".equals(flag);
            } else if (xml.getLocalName().equals("sheet")) {
                String target = targets.get(relation(xml));
                if (target != null) {
                    parts.add(target.startsWith("/") ? target.substring(1) : "xl/" + target);
                }
            }
        }
        List<String> shared = sharedStrings(zip);
        List<Sheet> sheets = new ArrayList<>();
        for (String part : parts) {
            if (zip.getEntry(part) != null && part.contains("worksheets/")) {
                sheets.add(sheet(open(zip, part), shared, from1904));
            }
        }
        return sheets;
    }

    /** Thuộc tính r:id; tên không gian XML khác nhau giữa hai kiểu lưu của Excel. */
    private static String relation(XMLStreamReader xml) {
        for (int i = 0; i < xml.getAttributeCount(); i++) {
            if (xml.getAttributeLocalName(i).equals("id") && xml.getAttributeNamespace(i) != null) {
                return xml.getAttributeValue(i);
            }
        }
        return null;
    }

    private static List<String> sharedStrings(ZipFile zip) throws IOException, XMLStreamException {
        List<String> strings = new ArrayList<>();
        if (zip.getEntry("xl/sharedStrings.xml") == null) {
            return strings;
        }
        XMLStreamReader xml = open(zip, "xl/sharedStrings.xml");
        while (xml.hasNext()) {
            if (xml.next() == XMLStreamConstants.START_ELEMENT && xml.getLocalName().equals("si")) {
                strings.add(text(xml, "si"));
            }
        }
        return strings;
    }

    /** Ghép các đoạn chữ t tới hết phần tử end, bỏ phần phiên âm rPh. */
    private static String text(XMLStreamReader xml, String end) throws XMLStreamException {
        StringBuilder result = new StringBuilder();
        boolean phonetic = false;
        while (xml.hasNext()) {
            int event = xml.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                if (xml.getLocalName().equals("rPh")) {
                    phonetic = true;
                } else if (xml.getLocalName().equals("t") && !phonetic) {
                    result.append(xml.getElementText());
                }
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                if (xml.getLocalName().equals("rPh")) {
                    phonetic = false;
                } else if (xml.getLocalName().equals(end)) {
                    break;
                }
            }
        }
        return result.toString();
    }

    private static Sheet sheet(XMLStreamReader xml, List<String> shared, boolean from1904)
            throws XMLStreamException {
        Sheet sheet = new Sheet(from1904);
        int row = 0;
        int column = 0;
        String type = null;
        while (xml.hasNext()) {
            if (xml.next() != XMLStreamConstants.START_ELEMENT) {
                continue;
            }
            switch (xml.getLocalName()) {
                case "row" -> {
                    String number = xml.getAttributeValue(null, "r");
                    row = number == null ? row + 1 : Integer.parseInt(number);
                    column = 0;
                }
                case "c" -> {
                    String place = xml.getAttributeValue(null, "r");
                    column = place == null ? column + 1 : column(place);
                    type = xml.getAttributeValue(null, "t");
                }
                case "is" -> put(sheet, row, column, text(xml, "is"), false);
                case "v" -> {
                    String value = xml.getElementText();
                    if ("s".equals(type)) {
                        int index = Integer.parseInt(value.strip());
                        put(sheet, row, column, index < shared.size() ? shared.get(index) : "", false);
                    } else if (type == null || type.equals("n")) {
                        put(sheet, row, column, plain(value), true);
                    } else {
                        put(sheet, row, column, value, false);
                    }
                }
                case "mergeCell" -> {
                    String[] corners = xml.getAttributeValue(null, "ref").split(":");
                    if (corners.length == 2 && column(corners[0]) == column(corners[1])) {
                        sheet.merges.add(
                                new Merge(column(corners[0]), row(corners[0]), row(corners[1])));
                    }
                }
                default -> {}
            }
        }
        return sheet;
    }

    private static void put(Sheet sheet, int row, int column, String value, boolean number) {
        String clean = value.replace('\u00a0', ' ').strip();
        if (!clean.isEmpty()) {
            sheet.rows
                    .computeIfAbsent(row, k -> new TreeMap<>())
                    .put(column, new Cell(clean, number));
        }
    }

    /** Excel lưu số dạng nhị phân, ví dụ 12.300000000000001; làm tròn để bỏ phần đuôi đó. */
    private static String plain(String value) {
        if (value.isBlank()) {
            return "";
        }
        return new BigDecimal(value.strip())
                .setScale(8, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }

    /** "AB12" là cột 28. */
    private static int column(String place) {
        int column = 0;
        for (int i = 0; i < place.length() && Character.isLetter(place.charAt(i)); i++) {
            column = column * 26 + Character.toUpperCase(place.charAt(i)) - 'A' + 1;
        }
        return column;
    }

    private static int row(String place) {
        return Integer.parseInt(place.replaceAll("\\D", ""));
    }

    private static XMLStreamReader open(ZipFile zip, String part)
            throws IOException, XMLStreamException {
        var entry = zip.getEntry(part);
        check(entry != null, "File này không phải file Excel .xlsx.");
        byte[] content;
        try (InputStream input = zip.getInputStream(entry)) {
            content = input.readNBytes((int) MAX_BYTES + 1);
        }
        check(content.length <= MAX_BYTES, "File Excel quá lớn.");
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        return factory.createXMLStreamReader(new java.io.ByteArrayInputStream(content));
    }
}
