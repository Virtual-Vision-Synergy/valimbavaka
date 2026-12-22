package org.vvs.valimbavaka.feature.dayclosing.controller;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dayclosing.service.ClosingFile;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingExportService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.shared.excel.web.ExcelHttpMessageConverter;

/** Closing of a locked day as a file (JR-06), xlsx or PDF. */
@Tag(name = "Business days")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "409", description = "The day is not closed (CONFLICT)")
})
@RestController
@RequestMapping("/api/v1/days/closing/export")
@Validated
public class DayClosingExportController {

    private final DayClosingExportService exportService;

    public DayClosingExportController(DayClosingExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping
    @Operation(
            summary = "Closing of a locked day as an xlsx workbook, today by default",
            description = "One sheet per block: information, cash, stock counted, articles sold.")
    @ApiResponse(responseCode = "200", description = "xlsx file named after the day")
    @HasPermission("days.close")
    public ResponseEntity<Resource> exportXlsx(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate date) {
        return download(exportService.exportXlsx(date), ExcelHttpMessageConverter.XLSX);
    }

    @GetMapping("/pdf")
    @Operation(
            summary = "Closing of a locked day as a PDF file, today by default",
            description = "Cash, stock counted and articles sold, one table under the other, with a place to sign.")
    @ApiResponse(responseCode = "200", description = "PDF file named after the day")
    @HasPermission("days.close")
    public ResponseEntity<Resource> exportPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate date) {
        return download(exportService.exportPdf(date), MediaType.APPLICATION_PDF);
    }

    private static ResponseEntity<Resource> download(ClosingFile file, MediaType type) {
        var disposition =
                ContentDisposition.attachment().filename(file.filename()).build();
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.content());
    }
}
