package io.swiczka.github.apigateway.client;

import io.swiczka.github.apigateway.exceptions.WarehouseApiException;
import io.swiczka.github.sharedcommon.dto.LayoutOwnerDto;
import io.swiczka.github.sharedcommon.security.InternalTokenFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

@Component
public class WarehouseApiClient {

    private static final Logger log = LoggerFactory.getLogger(WarehouseApiClient.class);
    private static final String GUEST_ID_HEADER = "X-Guest-Id";

    private final RestClient restClient;

    @Autowired
    public WarehouseApiClient(@Value("${warehouse.api.base-url}") final String baseUrl,
                              @Value("${internal.token}") final String internalToken) {
        this(RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(InternalTokenFilter.INTERNAL_TOKEN_HEADER, internalToken)
                .build());
    }

    WarehouseApiClient(final RestClient restClient) {
        this.restClient = restClient;
    }

    @Cacheable(
            value = "layout_owners",
            key = "#layoutId",
            unless = "#result == null"
    )
    public Optional<LayoutOwnerDto> getLayoutOwner(final Long layoutId, final String guestId) {
        log.info("Cache miss: querying warehouse API for layoutId={}", layoutId);
        try {
            final LayoutOwnerDto dto = restClient.get()
                    .uri("/api/warehouse/layout/{id}/owner", layoutId)
                    .header(GUEST_ID_HEADER, guestId)
                    .retrieve()
                    .body(LayoutOwnerDto.class);

            if (dto == null || dto.userId() == null) {
                return Optional.empty();
            }
            return Optional.of(dto);
        } catch (final HttpClientErrorException.NotFound e) {
            log.info("Layout owner not found for layoutId={}", layoutId);
            return Optional.empty();
        } catch (final RestClientException e) {
            throw new WarehouseApiException(
                    "Warehouse API call failed for layoutId=" + layoutId + ": " + e.getMessage(), e);
        }
    }
}
