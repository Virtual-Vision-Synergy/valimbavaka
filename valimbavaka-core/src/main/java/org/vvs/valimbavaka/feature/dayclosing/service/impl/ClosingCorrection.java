package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Instant;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;

/** Movement that brings the stock to the counted quantity, with the time of the count it comes from (JR-09). */
record ClosingCorrection(StockMovementCommand movement, Instant countedAt) {}
