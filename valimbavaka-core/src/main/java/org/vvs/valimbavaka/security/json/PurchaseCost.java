package org.vvs.valimbavaka.security.json;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import tools.jackson.databind.annotation.JsonSerialize;

/** Purchase cost of an output DTO: the JSON holds {@code null} without the permission {@value #READ_COST}. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
@JacksonAnnotationsInside
@JsonSerialize(using = PurchaseCostSerializer.class)
public @interface PurchaseCost {

    String READ_COST = "stocks.value";
}
