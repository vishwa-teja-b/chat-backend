package com.projects.chatapp.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker  // ✅ Enables WebSocket/STOMP messaging
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // ✅ This is the URL React will connect to
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("http://localhost:5173")
                .withSockJS(); // optional fallback support
    }

    // THIS CONFIG DEFINES WHO TALKS WITH WHOM I.E
    /*
        /app -----> frontend --> backend
        /topic & /queue  -> backend --> frontend
        /user ---> backend --> specific user
    * */

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // ✅ Prefix for messages going to controller methods
        registry.setApplicationDestinationPrefixes("/app");

        // ✅ Prefixes for outgoing messages (to subscribers)
        registry.enableSimpleBroker("/topic", "/queue", "/user");  // <---- This is the broker

        // ✅ Support private messages using /user/{username}/...
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
//        WebSocketMessageBrokerConfigurer.super.configureClientInboundChannel(registration);

        registration.interceptors(webSocketAuthInterceptor);
    }
}
