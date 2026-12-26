package org.opengoofy.index12306.biz.gatewayservice.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 禁止通过网关访问内部接口
 */
@Component
public class InnerPathGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange,
                             GatewayFilterChain chain) {

        boolean innerPath = exchange.getRequest()
                .getPath()
                .pathWithinApplication()
                .elements()
                .stream()
                .anyMatch(element ->
                        element instanceof PathContainer.PathSegment segment
                                && "inner".equals(segment.valueToMatch()));

        if (innerPath) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -100;
    }
}