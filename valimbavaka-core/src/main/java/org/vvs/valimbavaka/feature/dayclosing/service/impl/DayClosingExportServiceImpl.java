package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dayclosing.service.ClosingFile;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingExportService;

@Service
@Transactional(readOnly = true)
public class DayClosingExportServiceImpl implements DayClosingExportService {

    private final ClosingExportReader reader;
    private final ClosingFileWriter writer;

    DayClosingExportServiceImpl(ClosingExportReader reader, ClosingFileWriter writer) {
        this.reader = reader;
        this.writer = writer;
    }

    @Override
    public ClosingFile exportXlsx(@Nullable LocalDate date) {
        var data = reader.read(date);
        return file(data, "xlsx", writer.xlsx(data));
    }

    @Override
    public ClosingFile exportPdf(@Nullable LocalDate date) {
        var data = reader.read(date);
        return file(data, "pdf", writer.pdf(data));
    }

    private static ClosingFile file(ClosingExportData data, String extension, byte[] bytes) {
        return new ClosingFile("cloture-%s.%s".formatted(data.businessDate(), extension), new ByteArrayResource(bytes));
    }
}
