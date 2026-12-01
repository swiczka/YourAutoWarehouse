package io.swiczka.github.apiwarehouse.config;

import io.swiczka.github.sharedcommon.security.InternalTokenFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalTokenConfig {

    @Bean
    public InternalTokenFilter internalTokenFilter(
            @Value("${internal.allowed-tokens}") final String[] allowedTokens) {
        return new InternalTokenFilter(allowedTokens);
    }
}
