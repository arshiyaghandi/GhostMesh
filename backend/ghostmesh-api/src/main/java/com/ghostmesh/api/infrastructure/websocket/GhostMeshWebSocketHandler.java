package com.ghostmesh.api.infrastructure.websocket;

import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class GhostMeshWebSocketHandler implements WebSocketHandler {

    private final RealtimeEventBroadcaster broadcaster;

    public GhostMeshWebSocketHandler(RealtimeEventBroadcaster broadcaster) {
        this.broadcaster = broadcaster;
    }

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        return session.getHandshakeInfo().getPrincipal()
                .cast(Authentication.class)
                .map(Authentication::getPrincipal)
                .cast(GhostMeshPrincipal.class)
                .flatMap(principal -> {
                    Flux<String> events = broadcaster.streamForOrganization(principal.organizationId());
                    Flux<String> heartbeat = Flux.interval(Duration.ofSeconds(25))
                            .map(tick -> "{\"type\":\"HEARTBEAT\"}");
                    return session.send(Flux.merge(events, heartbeat).map(session::textMessage));
                })
                .switchIfEmpty(session.close());
    }
}
