package org.vvs.valimbavaka.feature.dayclosing.service;

import org.springframework.core.io.Resource;

/** A closing file ready to be downloaded (JR-06): the file name proposed to the browser and its bytes. */
public record ClosingFile(String filename, Resource content) {}
