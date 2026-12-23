package org.vvs.valimbavaka.shared.excel;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;

/** Écrit les cellules d'un classeur ; un style par format et par rôle pour tout le classeur (Excel limite leur nombre). */
final class ExcelCellWriter {

    private static final String YES = "Oui";
    private static final String NO = "Non";
    private static final String NEGATIVE_IN_RED = "%1$s;[Red]-%1$s";
    private static final String GENERAL = "General";
    private static final int DIGIT_GROUP = 3;

    private final Workbook workbook;
    private final ExcelProperties properties;
    private final CellStyle headerStyle;
    private final CellStyle numberHeaderStyle;
    private final Map<String, CellStyle> bodyStyles = new HashMap<>();
    private final Map<String, CellStyle> totalStyles = new HashMap<>();

    ExcelCellWriter(Workbook workbook, ExcelProperties properties) {
        this.workbook = workbook;
        this.properties = properties;
        this.headerStyle = createHeaderStyle(HorizontalAlignment.LEFT);
        this.numberHeaderStyle = createHeaderStyle(HorizontalAlignment.RIGHT);
    }

    /** L'en-tête suit l'alignement de sa colonne : à droite pour un format de nombre. */
    void writeHeader(Cell cell, String header, String format) {
        cell.setCellValue(header);
        cell.setCellStyle(isNumber(format) ? numberHeaderStyle : headerStyle);
    }

    /** Écrit la valeur et retourne sa longueur affichée, qui sert à ajuster la largeur de la colonne. */
    int write(Cell cell, @Nullable Object value, String format) {
        return write(cell, value, format, bodyStyles.computeIfAbsent(key(value, format), this::createBodyStyle));
    }

    /** Cellule de la ligne « Total », vide ou non : le fond couvre toute la ligne. */
    int writeTotal(Cell cell, @Nullable Object value, String format) {
        return write(cell, value, format, totalStyles.computeIfAbsent(key(value, format), this::createTotalStyle));
    }

    private int write(Cell cell, @Nullable Object value, String format, CellStyle style) {
        cell.setCellStyle(style);
        if (value == null) {
            return 0;
        }
        setValue(cell, value);
        String defaultFormat = defaultFormat(value);
        String effectiveFormat = format.isEmpty() ? defaultFormat : format;
        return defaultFormat.isEmpty() ? displayLength(value, effectiveFormat) : effectiveFormat.length();
    }

    /** Format de la cellule, vide pour un texte ; un nombre négatif s'affiche en rouge. */
    private String key(@Nullable Object value, String format) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number) {
            return format.isEmpty() ? GENERAL : NEGATIVE_IN_RED.formatted(format);
        }
        return format.isEmpty() ? defaultFormat(value) : format;
    }

    private void setValue(Cell cell, Object value) {
        switch (value) {
            case Number number -> cell.setCellValue(number.doubleValue());
            case Boolean bool -> cell.setCellValue(bool ? YES : NO);
            case LocalDate date -> cell.setCellValue(date);
            case LocalDateTime dateTime -> cell.setCellValue(dateTime);
            case Instant instant -> cell.setCellValue(atZone(instant));
            case OffsetDateTime dateTime -> cell.setCellValue(atZone(dateTime.toInstant()));
            case ZonedDateTime dateTime -> cell.setCellValue(atZone(dateTime.toInstant()));
            case Date date -> cell.setCellValue(date);
            case Enum<?> constant -> cell.setCellValue(constant.name());
            default -> cell.setCellValue(value.toString());
        }
    }

    /** Format appliqué quand l'annotation n'en donne pas ; vide pour les valeurs qui ne sont pas des dates. */
    private String defaultFormat(Object value) {
        return switch (value) {
            case LocalDate date -> properties.format().date();
            case LocalDateTime dateTime -> properties.format().datetime();
            case Instant instant -> properties.format().datetime();
            case OffsetDateTime dateTime -> properties.format().datetime();
            case ZonedDateTime dateTime -> properties.format().datetime();
            case Date date -> properties.format().datetime();
            default -> "";
        };
    }

    private static int displayLength(Object value, String format) {
        return switch (value) {
            case Boolean bool -> YES.length();
            case Number number when !format.isEmpty() -> numberLength(number, format);
            case BigDecimal decimal -> decimal.toPlainString().length();
            case Enum<?> constant -> constant.name().length();
            default -> value.toString().length();
        };
    }

    /** Signe, chiffres entiers avec leurs séparateurs de milliers, puis les décimales du format. */
    private static int numberLength(Number number, String format) {
        int digits = new BigDecimal(number.toString()).toBigInteger().toString().length();
        int decimals = format.indexOf('.') < 0 ? 0 : format.length() - format.indexOf('.');
        return digits + digits / DIGIT_GROUP + decimals + 1;
    }

    private LocalDateTime atZone(Instant instant) {
        return LocalDateTime.ofInstant(instant, properties.timeZone());
    }

    private static boolean isNumber(String format) {
        return format.startsWith("#") || format.startsWith("0") || format.equals(GENERAL);
    }

    private CellStyle createHeaderStyle(HorizontalAlignment alignment) {
        CellStyle style = workbook.createCellStyle();
        align(style, alignment);
        style.setFont(boldFont(ExportPalette.ON_BRAND));
        fill(style, ExportPalette.BRAND);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private CellStyle createBodyStyle(String format) {
        CellStyle style = createStyle(format);
        style.setBorderBottom(BorderStyle.THIN);
        if (style instanceof XSSFCellStyle xssf) {
            xssf.setBottomBorderColor(new XSSFColor(ExportPalette.LINE, null));
        }
        return style;
    }

    private CellStyle createTotalStyle(String format) {
        CellStyle style = createStyle(format);
        style.setFont(boldFont(ExportPalette.BRAND));
        fill(style, ExportPalette.TOTAL_BACKGROUND);
        style.setBorderTop(BorderStyle.MEDIUM);
        return style;
    }

    private CellStyle createStyle(String format) {
        CellStyle style = workbook.createCellStyle();
        align(style, isNumber(format) ? HorizontalAlignment.RIGHT : HorizontalAlignment.LEFT);
        if (!format.isEmpty()) {
            style.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat(format));
        }
        return style;
    }

    private Font boldFont(Color color) {
        Font font = workbook.createFont();
        font.setBold(true);
        if (font instanceof XSSFFont xssf) {
            xssf.setColor(new XSSFColor(color, null));
        }
        return font;
    }

    /** Un retrait sépare un montant, à droite, du texte de la colonne suivante. */
    private static void align(CellStyle style, HorizontalAlignment alignment) {
        style.setAlignment(alignment);
        style.setIndention((short) 1);
    }

    private static void fill(CellStyle style, Color color) {
        style.setFillForegroundColor(new XSSFColor(color, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
    }
}
