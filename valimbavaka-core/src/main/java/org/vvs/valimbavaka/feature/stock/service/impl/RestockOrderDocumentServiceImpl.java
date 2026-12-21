package org.vvs.valimbavaka.feature.stock.service.impl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.stock.domain.RestockOrderStatus;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderDocumentRowRDto;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderLineRDto;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderWDto;
import org.vvs.valimbavaka.feature.stock.mapper.RestockOrderMapper;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderDocumentService;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderFile;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderService;
import org.vvs.valimbavaka.shared.excel.PdfExporter;

@Service
@Transactional(readOnly = true)
public class RestockOrderDocumentServiceImpl implements RestockOrderDocumentService {

    private static final String TITLE = "Bon de réapprovisionnement";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RestockOrderService restockOrderService;
    private final RestockOrderMapper restockOrderMapper;
    private final PdfExporter pdfExporter;
    private final Clock clock;

    RestockOrderDocumentServiceImpl(
            RestockOrderService restockOrderService,
            RestockOrderMapper restockOrderMapper,
            PdfExporter pdfExporter,
            Clock clock) {
        this.restockOrderService = restockOrderService;
        this.restockOrderMapper = restockOrderMapper;
        this.pdfExporter = pdfExporter;
        this.clock = clock;
    }

    @Override
    public RestockOrderFile renderDraft(RestockOrderWDto request) {
        var lines = restockOrderService.previewLines(request);
        var today = LocalDate.now(clock.withZone(StockAlertPolicy.BUSINESS_ZONE));
        var details = List.of(
                "Brouillon établi le " + DAY.format(today),
                "Document non validé : aucune référence n'est attribuée et aucun bon n'est enregistré.");
        var filename = "bon-reapprovisionnement-brouillon-%s.pdf".formatted(today);
        return new RestockOrderFile(filename, render("BROUILLON · " + TITLE, details, lines));
    }

    @Override
    public RestockOrderFile renderOrder(UUID restockOrderId) {
        var order = restockOrderService.getRestockOrderById(restockOrderId);
        var createdOn = LocalDate.ofInstant(order.createdAt(), StockAlertPolicy.BUSINESS_ZONE);
        var status = order.status() == RestockOrderStatus.RECEIVED ? "réceptionné" : "en attente de livraison";
        var details = List.of("Référence " + order.reference(), "Établi le " + DAY.format(createdOn) + " · " + status);
        var title = TITLE + " " + order.reference();
        return new RestockOrderFile(order.reference() + ".pdf", render(title, details, order.lines()));
    }

    private Resource render(String title, List<String> details, List<RestockOrderLineRDto> lines) {
        var rows = lines.stream().map(restockOrderMapper::toDocumentRow);
        var report = PdfExporter.report(title, RestockOrderDocumentRowRDto.class, rows)
                .withDetails(details)
                .withSummary(List.of(lines.size() + " article(s) à commander"));
        var out = new ByteArrayOutputStream();
        try {
            pdfExporter.export(report, out);
        } catch (IOException e) {
            throw new UncheckedIOException("PDF « " + title + " » impossible", e);
        }
        return new ByteArrayResource(out.toByteArray());
    }
}
