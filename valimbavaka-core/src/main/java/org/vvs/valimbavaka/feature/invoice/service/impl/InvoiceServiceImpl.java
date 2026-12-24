package org.vvs.valimbavaka.feature.invoice.service.impl;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.invoice.domain.Invoice;
import org.vvs.valimbavaka.feature.invoice.dto.InvoiceRDto;
import org.vvs.valimbavaka.feature.invoice.mapper.InvoiceMapper;
import org.vvs.valimbavaka.feature.invoice.repository.InvoiceRepository;
import org.vvs.valimbavaka.feature.invoice.service.InvoiceService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.sale.dto.SaleRDto;
import org.vvs.valimbavaka.feature.sale.service.SaleService;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class InvoiceServiceImpl implements InvoiceService {

    static final String RESOURCE_TYPE = "INVOICE";

    private static final Logger log = LoggerFactory.getLogger(InvoiceServiceImpl.class);

    private final InvoiceRepository invoiceRepository;
    private final InvoiceMapper invoiceMapper;
    private final InvoiceDrafts drafts;
    private final SaleService saleService;
    private final JournalService journalService;

    InvoiceServiceImpl(
            InvoiceRepository invoiceRepository,
            InvoiceMapper invoiceMapper,
            InvoiceDrafts drafts,
            SaleService saleService,
            JournalService journalService) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceMapper = invoiceMapper;
        this.drafts = drafts;
        this.saleService = saleService;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public InvoiceRDto issueForSale(UUID saleId) {
        var existing = invoiceRepository.findBySaleId(saleId);
        if (existing.isPresent()) {
            return invoiceMapper.toRDto(existing.get());
        }
        return issue(saleService.getSaleById(saleId));
    }

    @Override
    @Transactional
    public InvoiceRDto regenerateForSale(UUID saleId) {
        var existing = invoiceRepository.findBySaleId(saleId);
        if (existing.isPresent()) {
            var invoice = existing.get();
            journalService.record(
                    JournalAction.UPDATE,
                    RESOURCE_TYPE,
                    invoice.getId(),
                    "Facture %s régénérée · vente %s".formatted(invoice.getNumber(), invoice.getSaleNumber()));
            log.info("Facture {} régénérée", invoice.getNumber());
            return invoiceMapper.toRDto(invoice);
        }
        return issue(saleService.getSaleById(saleId));
    }

    private InvoiceRDto issue(SaleRDto sale) {
        var draft = drafts.of(sale);
        var year = draft.businessDate().getYear();
        var number = "FAC-%d-%04d".formatted(year, invoiceRepository.nextNumber(year));
        var invoice = invoiceRepository.save(Invoice.issue(number, draft));
        journalService.record(JournalAction.CREATE, RESOURCE_TYPE, invoice.getId(), description(number, sale));
        log.info("Facture {} émise pour la vente {}", number, sale.number());
        return invoiceMapper.toRDto(invoice);
    }

    @Override
    public InvoiceRDto getInvoiceById(UUID invoiceId) {
        var invoice = invoiceRepository
                .findById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Facture introuvable : " + invoiceId));
        return invoiceMapper.toRDto(invoice);
    }

    @Override
    public InvoiceRDto getInvoiceBySaleId(UUID saleId) {
        var invoice = invoiceRepository
                .findBySaleId(saleId)
                .orElseThrow(() -> new NotFoundException("Facture introuvable pour la vente : " + saleId));
        return invoiceMapper.toRDto(invoice);
    }

    @Override
    public Optional<InvoiceRDto> findInvoiceBySaleId(UUID saleId) {
        return invoiceRepository.findBySaleId(saleId).map(invoiceMapper::toRDto);
    }

    /** E.g. {@code Facture FAC-2026-0042 · vente VTE-0042 · 64 000 Ar · Espèces}. */
    private static String description(String number, SaleRDto sale) {
        return "Facture %s · vente %s · %s · %s"
                .formatted(number, sale.number(), FrenchNumbers.ariary(sale.total()), paymentLabels(sale));
    }

    private static String paymentLabels(SaleRDto sale) {
        return sale.payments().stream()
                .map(payment -> payment.paymentMethod().label())
                .collect(Collectors.joining(" + "));
    }
}
