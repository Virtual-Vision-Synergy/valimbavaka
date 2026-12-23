package org.vvs.valimbavaka.security.json;

import java.math.BigDecimal;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import org.vvs.valimbavaka.security.CurrentPermissions;

/** Writes {@code null} in place of a purchase cost for a user who may not see the value of the stock (seller). */
public class PurchaseCostSerializer extends ValueSerializer<BigDecimal> {

    @Override
    public void serialize(BigDecimal cost, JsonGenerator generator, SerializationContext context) {
        if (CurrentPermissions.has(PurchaseCost.READ_COST)) {
            generator.writeNumber(cost);
        } else {
            generator.writeNull();
        }
    }
}
