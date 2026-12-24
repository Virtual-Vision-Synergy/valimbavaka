package org.vvs.valimbavaka.security.json;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import org.vvs.valimbavaka.security.CurrentPermissions;

/** Writes {@code null} in place of a purchase cost, or of a margin that gives it away, for a user who may not see the value of the stock (seller). */
public class PurchaseCostSerializer extends ValueSerializer<Number> {

    @Override
    public void serialize(Number cost, JsonGenerator generator, SerializationContext context) {
        if (CurrentPermissions.has(PurchaseCost.READ_COST)) {
            generator.writePOJO(cost);
        } else {
            generator.writeNull();
        }
    }
}
