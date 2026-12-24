package org.vvs.valimbavaka.feature.shooting.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.shooting.domain.ShootingStatus;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingRDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingReturnWDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/**
 * Shooting exits (SHO-01): products taken out of the stock for a photo shooting, not counted as losses, then returned
 * to the stock (SHO-02).
 */
public interface ShootingService {

    /** Most recent first; {@code status} null = every status. */
    PageResponse<ShootingRDto> getShootings(PageQuery query, @Nullable ShootingStatus status);

    ShootingRDto getShootingById(UUID shootingId);

    /**
     * Records the exit with status {@code OUT} and one {@code SHOOTING} stock movement per article, in one
     * transaction: 404 if an article is unknown, 422 if the location is unknown or inactive, the expected return is
     * not in the future or an article appears twice, 409 if a location would end up with a negative stock.
     */
    ShootingRDto createShooting(ShootingWDto request);

    /**
     * Returns the products article by article (SHO-02, SRV-05), in one transaction: one positive {@code RETURN} stock
     * movement per returned article, into the location the exit was taken from. What is broken or lost left the stock
     * with the exit and never comes back: the reason is kept on the exit and in the journal. The status becomes {@code
     * RETURNED} once nothing is out any more. 404 if the exit is unknown, 409 if it is already returned, 422 if an
     * article is not part of it, comes back in excess or if the location has become inactive.
     *
     * @param request {@code null} = everything still out comes back
     */
    ShootingRDto returnShooting(UUID shootingId, @Nullable ShootingReturnWDto request);
}
