package org.vvs.valimbavaka.feature.stock.service;

import org.springframework.core.io.Resource;

/** A document ready to be downloaded: the file name proposed to the browser and its bytes. */
public record RestockOrderFile(String filename, Resource content) {}
